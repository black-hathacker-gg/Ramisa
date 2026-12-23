package com.example.core.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.core.ai.RamisaSafetyEngine
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Sensor-based crash candidate detector using accelerometer + gyroscope.
 *
 * Safety invariant: this manager only reports a candidate assessment to the UI.
 * It never starts, blocks, delays, or autonomously sends an SOS. A countdown
 * confirmation by the user is always required before opening the SOS flow.
 */
class CrashDetectionManager(
  context: Context,
  private val onAssessment: (RamisaSafetyEngine.CrashAssessment) -> Unit
) {
  private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
  private val handler = Handler(Looper.getMainLooper())

  private var running = false
  private var lastAccelG = 0f
  private var lastGyro = 0f
  private var peakImpactG = 0f
  private var peakGyro = 0f
  private var impactAtElapsedMs = 0L
  private var pendingEvaluation: Runnable? = null
  private var lastAssessmentAtMs = 0L

  private val accelerometerListener = object : SensorEventListener {
    override fun onSensorChanged(event: SensorEvent) {
      if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
      val x = event.values.getOrElse(0) { 0f }
      val y = event.values.getOrElse(1) { 0f }
      val z = event.values.getOrElse(2) { 0f }
      val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
      lastAccelG = g

      // Suppress duplicate spurious spikes from a single impact window.
      val now = SystemClock.elapsedRealtime()
      if (now - lastAssessmentAtMs < 4_000L) return

      // Cancel pending evaluation if active movement resumes after a brief settling window.
      if (impactAtElapsedMs > 0L) {
        if (g > peakImpactG) peakImpactG = g
        if (lastGyro > peakGyro) peakGyro = lastGyro
        val elapsedSinceImpact = now - impactAtElapsedMs
        if (elapsedSinceImpact > MOVEMENT_SETTLE_MS && abs(g - 1.0f) > ACTIVE_MOVEMENT_DELTA_G) {
          pendingEvaluation?.let { handler.removeCallbacks(it) }
          pendingEvaluation = null
          impactAtElapsedMs = 0L
          peakImpactG = 0f
          peakGyro = 0f
        }
        return
      }

      if (g >= DEFAULT_IMPACT_THRESHOLD_G) {
        peakImpactG = g
        peakGyro = lastGyro
        val immediate = RamisaSafetyEngine.evaluateCrashImpact(
          accelMagnitudeG = peakImpactG,
          gyroMagnitude = peakGyro,
          postImpactImmobileMs = 0L
        )
        if (immediate.isLikelyCrash) {
          lastAssessmentAtMs = now
          peakImpactG = 0f
          peakGyro = 0f
          onAssessment(immediate)
        } else {
          // Possible impact: wait for post-impact immobility before offering confirmation.
          impactAtElapsedMs = now
          pendingEvaluation?.let { handler.removeCallbacks(it) }
          val runnable = Runnable {
            if (!running || impactAtElapsedMs == 0L) return@Runnable
            val immobileMs = SystemClock.elapsedRealtime() - impactAtElapsedMs
            val assessment = RamisaSafetyEngine.evaluateCrashImpact(
              accelMagnitudeG = peakImpactG.coerceAtLeast(DEFAULT_IMPACT_THRESHOLD_G),
              gyroMagnitude = peakGyro,
              postImpactImmobileMs = immobileMs
            )
            impactAtElapsedMs = 0L
            peakImpactG = 0f
            peakGyro = 0f
            if (assessment.isImpactDetected) {
              lastAssessmentAtMs = SystemClock.elapsedRealtime()
              onAssessment(assessment)
            }
          }
          pendingEvaluation = runnable
          handler.postDelayed(runnable, IMMOBILITY_WAIT_MS)
        }
      }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
  }

  private val gyroscopeListener = object : SensorEventListener {
    override fun onSensorChanged(event: SensorEvent) {
      if (event.sensor.type != Sensor.TYPE_GYROSCOPE) return
      val x = event.values.getOrElse(0) { 0f }
      val y = event.values.getOrElse(1) { 0f }
      val z = event.values.getOrElse(2) { 0f }
      val gyro = sqrt(x * x + y * y + z * z)
      lastGyro = gyro
      if (impactAtElapsedMs > 0L && gyro > peakGyro) peakGyro = gyro
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
  }

  fun hasSensors(): Boolean = accelerometer != null

  fun isRunning(): Boolean = running

  fun start(): Boolean {
    if (running) return true
    val manager = sensorManager ?: return false
    val accel = accelerometer ?: return false
    running = true
    lastAccelG = 0f
    lastGyro = 0f
    peakImpactG = 0f
    peakGyro = 0f
    impactAtElapsedMs = 0L
    val ok = manager.registerListener(accelerometerListener, accel, SensorManager.SENSOR_DELAY_UI)
    gyroscope?.let { manager.registerListener(gyroscopeListener, it, SensorManager.SENSOR_DELAY_UI) }
    if (!ok) running = false
    return ok
  }

  fun stop() {
    running = false
    pendingEvaluation?.let { handler.removeCallbacks(it) }
    pendingEvaluation = null
    impactAtElapsedMs = 0L
    peakImpactG = 0f
    peakGyro = 0f
    sensorManager?.unregisterListener(accelerometerListener)
    sensorManager?.unregisterListener(gyroscopeListener)
  }

  /** Demo/simulator trigger: delivers a high-impact assessment that still requires explicit confirmation. */
  fun simulateCrash() {
    val assessment = RamisaSafetyEngine.evaluateCrashImpact(
      accelMagnitudeG = 4.8f,
      gyroMagnitude = 4.2f,
      postImpactImmobileMs = 9_000L
    )
    lastAssessmentAtMs = SystemClock.elapsedRealtime()
    onAssessment(assessment)
  }

  companion object {
    const val DEFAULT_IMPACT_THRESHOLD_G = 2.7f
    const val IMMOBILITY_WAIT_MS = 8_000L
    const val MOVEMENT_SETTLE_MS = 1_500L
    const val ACTIVE_MOVEMENT_DELTA_G = 0.6f
  }
}
