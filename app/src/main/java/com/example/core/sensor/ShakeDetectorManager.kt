package com.example.core.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.example.core.service.RamisaSafetyService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * Feeds the accelerometer to [ShakeClassifier] and passes its verdicts to [ShakeSos]: a clear shake
 * sends the SOS, a possible one asks "Are you OK?" first.
 */
object ShakeDetectorManager : SensorEventListener {

    private const val TAG = "ShakeDetectorManager"
    private const val SHAKE_THRESHOLD_GRAVITY = 2.7F
    private const val PREFS = "hardware_safety"
    private const val SHAKE_ENABLED = "shake_enabled"
    private const val SHAKE_THRESHOLD = "shake_threshold"

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private val classifier = ShakeClassifier()
    private var wakeLock: PowerManager.WakeLock? = null

    private val _isShakeDetectionEnabled = MutableStateFlow(false)
    val isShakeDetectionEnabled: StateFlow<Boolean> = _isShakeDetectionEnabled.asStateFlow()

    fun setShakeDetectionEnabled(enabled: Boolean, context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SHAKE_ENABLED, enabled).apply()
        _isShakeDetectionEnabled.value = enabled
        if (enabled) {
            initialize(context)
            RamisaSafetyService.startService(context)
        } else {
            unregister()
            ShakeSos.cancelCheck(context)
        }
    }

    /** On unless the person switched it off. */
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SHAKE_ENABLED, true)

    fun sensitivity(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(SHAKE_THRESHOLD, SHAKE_THRESHOLD_GRAVITY)

    fun setSensitivity(context: Context, threshold: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat(SHAKE_THRESHOLD, threshold).apply()
    }

    fun register(context: Context) {
        if (!_isShakeDetectionEnabled.value) return
        try {
            if (sensorManager == null) {
                sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            }
            accelerometer?.let { sensor ->
                sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
                holdCpu(context)
                Log.d(TAG, "ShakeDetector registered successfully.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register ShakeDetector: ${e.message}")
        }
    }

    fun unregister() {
        try {
            sensorManager?.unregisterListener(this)
            classifier.reset()
            wakeLock?.let { if (it.isHeld) it.release() }
            Log.d(TAG, "ShakeDetector unregistered.")
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering ShakeDetector: ${e.message}")
        }
    }

    /** Most phones stop accelerometer events when the CPU sleeps, i.e. in a pocket with the screen off. */
    @SuppressLint("WakelockTimeout")
    private fun holdCpu(context: Context) {
        val lock = wakeLock ?: (context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ramisa:shake")
            ?.apply { setReferenceCounted(false) }
            ?.also { wakeLock = it }
        if (lock?.isHeld == false) lock.acquire()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !_isShakeDetectionEnabled.value) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val gX = x / SensorManager.GRAVITY_EARTH
        val gY = y / SensorManager.GRAVITY_EARTH
        val gZ = z / SensorManager.GRAVITY_EARTH

        // gForce will be close to 1 when there is no movement
        val gForce = sqrt((gX * gX + gY * gY + gZ * gZ).toDouble()).toFloat()

        val context = appContext ?: return
        when (classifier.onSample(gForce, SystemClock.elapsedRealtime(), sensitivity(context))) {
            ShakeClassifier.Verdict.CLEAR -> ShakeSos.onClearShake(context)
            ShakeClassifier.Verdict.LIKELY -> ShakeSos.ask(context, sendsIfSilent = true)
            ShakeClassifier.Verdict.UNSURE -> ShakeSos.ask(context, sendsIfSilent = false)
            ShakeClassifier.Verdict.NONE -> Unit
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        _isShakeDetectionEnabled.value = isEnabled(context)
        register(context)
    }
}
