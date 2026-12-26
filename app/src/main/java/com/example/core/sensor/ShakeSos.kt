package com.example.core.sensor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.core.sms.EmergencySmsDispatcher
import com.example.core.sms.SmsDispatchReport
import com.example.data.repository.AppSessionManager
import com.example.features.lockscreen.LockScreenSosManager
import com.example.features.shake.ShakeCheckActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** An open "Are you OK?" question. [sendsIfSilent] says what happens when the minute runs out. */
data class ShakeCheck(val id: String, val deadlineElapsed: Long, val sendsIfSilent: Boolean)

/**
 * What happens after a shake: send the SOS, or ask first. A question is settled exactly once, by an
 * answer, by the clock or by a clear shake; whichever comes first removes it from [pending].
 */
object ShakeSos {
  const val ANSWER_WINDOW_MS = 60_000L
  private const val TAG = "ShakeSos"
  private const val CHANNEL_ID = "ramisa_shake_check"
  private const val CHECK_NOTIFICATION_ID = 8101
  private const val RESULT_NOTIFICATION_ID = 8102
  private const val REPEAT_SOS_MS = 10_000L
  private const val QUIET_AFTER_CHECK_MS = 120_000L
  private val START_PATTERN = longArrayOf(0, 300, 150, 300, 150, 500)
  private val REMINDER_PATTERN = longArrayOf(0, 200, 150, 200)

  private val handler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _pending = MutableStateFlow<ShakeCheck?>(null)
  val pending: StateFlow<ShakeCheck?> = _pending.asStateFlow()

  private var lastSosAt = Long.MIN_VALUE
  private var quietUntil = 0L
  @Volatile private var shownCheckId: String? = null

  /** Replaced in tests, which must never reach the SMS stack. */
  internal var send: suspend (Context, String, String) -> SmsDispatchReport = { context, note, eventId ->
    EmergencySmsDispatcher.dispatchEmergencySms(context = context, customNote = note, eventId = eventId)
  }

  /** Three hard shakes. Also settles an open question, because the answer is now obvious. */
  fun onClearShake(context: Context) {
    val app = context.applicationContext
    val now = SystemClock.elapsedRealtime()
    if (lastSosAt != Long.MIN_VALUE && now - lastSosAt < REPEAT_SOS_MS) return
    cancelCheck(app)
    vibrate(app, START_PATTERN)
    sendSos(app, "Triggered by shaking the phone")
  }

  fun ask(context: Context, sendsIfSilent: Boolean) {
    val app = context.applicationContext
    val now = SystemClock.elapsedRealtime()
    if (now < quietUntil) return
    val check = ShakeCheck(UUID.randomUUID().toString(), now + ANSWER_WINDOW_MS, sendsIfSilent)
    if (!_pending.compareAndSet(null, check)) return
    AppSessionManager.initializeLanguage(app)

    vibrate(app, START_PATTERN)
    showQuestion(app, check)
    // Works while RAMISA is on screen. Otherwise Android uses the notification's full-screen intent.
    runCatching { app.startActivity(checkIntent(app)) }

    for (delay in longArrayOf(30_000L, 50_000L)) {
      handler.postDelayed({ if (_pending.value == check) vibrate(app, REMINDER_PATTERN) }, delay)
    }
    handler.postDelayed({ onTimeUp(app, check) }, ANSWER_WINDOW_MS)
  }

  /** [checkId] keeps a stale notification button from answering a newer question. */
  fun answer(context: Context, checkId: String, isOk: Boolean) {
    val app = context.applicationContext
    val check = _pending.value?.takeIf { it.id == checkId } ?: return
    if (!settle(app, check)) return
    if (!isOk) sendSos(app, "Asked for help after the phone was shaken")
  }

  fun cancelCheck(context: Context) {
    _pending.value?.let { settle(context.applicationContext, it) }
  }

  /** The question reached the screen, so silence is meaningful even without notifications. */
  fun markShown(checkId: String) { shownCheckId = checkId }

  private fun onTimeUp(context: Context, check: ShakeCheck) {
    val couldAnswer = shownCheckId == check.id || NotificationManagerCompat.from(context).areNotificationsEnabled()
    if (!settle(context, check)) return
    if (!check.sendsIfSilent) return
    if (couldAnswer) sendSos(context, "No reply to a safety check after the phone was shaken")
    else Log.w(TAG, "Check expired without ever being visible; no SOS sent.")
  }

  private fun settle(context: Context, check: ShakeCheck): Boolean {
    if (!_pending.compareAndSet(check, null)) return false
    quietUntil = SystemClock.elapsedRealtime() + QUIET_AFTER_CHECK_MS
    NotificationManagerCompat.from(context).cancel(CHECK_NOTIFICATION_ID)
    return true
  }

  private fun sendSos(context: Context, note: String) {
    val now = SystemClock.elapsedRealtime()
    lastSosAt = now
    quietUntil = now + QUIET_AFTER_CHECK_MS
    val eventId = "shake-${UUID.randomUUID()}"
    runCatching { context.startActivity(sosScreenIntent(context)) }
    scope.launch {
      try {
        val report = send(context, note, eventId)
        showResult(context, report)
        if (!report.isTerminal) {
          withTimeoutOrNull(90_000L) {
            EmergencySmsDispatcher.reports.map { it[eventId] }.first { it?.isTerminal == true }
          }?.let { showResult(context, it) }
        }
      } catch (error: Exception) {
        Log.e(TAG, "Shake SOS failed: ${error.message}")
        showResult(context, null)
      }
    }
  }

  // ── Notifications ────────────────────────────────────────────────────────────────────

  private fun showQuestion(context: Context, check: ShakeCheck) {
    val bn = AppSessionManager.isBanglaLanguage.value
    val open = PendingIntent.getActivity(context, 811, checkIntent(context), PENDING_FLAGS)
    val text = when {
      check.sendsIfSilent && bn -> "১ মিনিটের মধ্যে উত্তর না দিলে SOS পাঠানো হবে।"
      check.sendsIfSilent -> "SOS will be sent if you don’t answer within 1 minute."
      bn -> "আপনি না চাইলে কিছু পাঠানো হবে না।"
      else -> "Nothing is sent unless you ask for help."
    }
    post(context, CHECK_NOTIFICATION_ID, builder(context)
      .setContentTitle(if (bn) "আপনি ঠিক আছেন?" else "Are you OK?")
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setOngoing(true)
      .setWhen(System.currentTimeMillis() + ANSWER_WINDOW_MS)
      .setUsesChronometer(true)
      .setChronometerCountDown(true)
      .setContentIntent(open)
      .setFullScreenIntent(open, true)
      .addAction(0, if (bn) "আমি ঠিক আছি" else "I’m OK", answerIntent(context, check.id, isOk = true))
      .addAction(0, if (bn) "না, SOS পাঠান" else "No, send SOS", answerIntent(context, check.id, isOk = false)))
  }

  private fun showResult(context: Context, report: SmsDispatchReport?) {
    val bn = AppSessionManager.isBanglaLanguage.value
    val title = when {
      report != null && report.successCount > 0 -> if (bn) "SOS পাঠানো হয়েছে" else "SOS sent"
      report != null && report.pendingCount > 0 -> if (bn) "SOS পাঠানো হচ্ছে" else "Sending SOS"
      report != null && report.unknownCount > 0 -> if (bn) "SOS গেছে কি না নিশ্চিত নয়" else "SOS may not have been sent"
      else -> if (bn) "SOS পাঠানো যায়নি" else "SOS was not sent"
    }
    val text = report?.statusSummary ?: if (bn) "RAMISA খুলে আবার চেষ্টা করুন।" else "Open RAMISA and try again."
    post(context, RESULT_NOTIFICATION_ID, builder(context)
      .setContentTitle(title)
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setAutoCancel(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(PendingIntent.getActivity(context, 812, sosScreenIntent(context), PENDING_FLAGS)))
  }

  private fun builder(context: Context): NotificationCompat.Builder {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(CHANNEL_ID, "Shake safety check", NotificationManager.IMPORTANCE_HIGH).apply {
        description = "Asks if you are OK after a possible emergency shake, and reports shake SOS results."
        lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        // Silent, and vibration is driven by vibrate(): a ringtone could give the person away.
        setSound(null, null)
        enableVibration(false)
      }
      (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
    }
    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
  }

  private fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
    try {
      NotificationManagerCompat.from(context).notify(id, builder.build())
    } catch (error: SecurityException) {
      Log.w(TAG, "Notifications are not allowed: ${error.message}")
    }
  }

  private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

  private fun checkIntent(context: Context) =
    Intent(context, ShakeCheckActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  internal fun sosScreenIntent(context: Context) = Intent(context, MainActivity::class.java).apply {
    putExtra(LockScreenSosManager.EXTRA_OPEN_EMERGENCY, true)
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
  }

  private fun answerIntent(context: Context, checkId: String, isOk: Boolean): PendingIntent =
    PendingIntent.getBroadcast(context, if (isOk) 813 else 814,
      Intent(context, ShakeCheckReceiver::class.java)
        .putExtra(ShakeCheckReceiver.EXTRA_CHECK_ID, checkId)
        .putExtra(ShakeCheckReceiver.EXTRA_IS_OK, isOk),
      PENDING_FLAGS)

  /** Alarm usage, so it is felt from the background and in Do Not Disturb. */
  @Suppress("DEPRECATION")
  private fun vibrate(context: Context, pattern: LongArray) {
    try {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
      else context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1), alarm)
      else vibrator?.vibrate(pattern, -1, alarm)
    } catch (error: Exception) {
      Log.e(TAG, "Could not vibrate: ${error.message}")
    }
  }

  internal fun resetForTest() {
    handler.removeCallbacksAndMessages(null)
    _pending.value = null
    lastSosAt = Long.MIN_VALUE
    quietUntil = 0L
    shownCheckId = null
  }
}

/** The two notification buttons. */
class ShakeCheckReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val checkId = intent.getStringExtra(EXTRA_CHECK_ID) ?: return
    if (!intent.hasExtra(EXTRA_IS_OK)) return
    ShakeSos.answer(context, checkId, intent.getBooleanExtra(EXTRA_IS_OK, true))
  }

  companion object {
    const val EXTRA_CHECK_ID = "check_id"
    const val EXTRA_IS_OK = "is_ok"
  }
}
