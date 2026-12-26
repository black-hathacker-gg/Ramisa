package com.example.features.shake

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.sensor.ShakeSos
import com.example.data.repository.AppSessionManager
import com.example.ui.patterns.AreYouOkLayout
import com.example.ui.theme.RamisaTheme
import kotlinx.coroutines.delay

/**
 * "Are you OK?" over the lock screen. Only shows [ShakeSos.pending]; the countdown itself runs in
 * ShakeSos, so leaving this screen does not stop it.
 */
class ShakeCheckActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    enableEdgeToEdge()
    AppSessionManager.initializeLanguage(applicationContext)

    setContent {
      val check by ShakeSos.pending.collectAsStateWithLifecycle()
      val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
      var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
      LaunchedEffect(check?.id) {
        val id = check?.id
        if (id == null) finish() else {
          ShakeSos.markShown(id)
          while (true) { now = SystemClock.elapsedRealtime(); delay(200) }
        }
      }
      check?.let { open ->
        val left = (open.deadlineElapsed - now).coerceIn(0L, ShakeSos.ANSWER_WINDOW_MS)
        RamisaTheme {
          AreYouOkLayout(
            reason = if (isBangla) "মনে হলো ফোনটি ঝাঁকানো হয়েছে।" else "That felt like a shake.",
            atZero = when {
              open.sendsIfSilent && isBangla -> "সেকেন্ড পরে আপনার মানুষের কাছে SOS যাবে।"
              open.sendsIfSilent -> "seconds until SOS goes to your people."
              isBangla -> "সেকেন্ড পরে এটি বন্ধ হবে। নিজে থেকে কিছু পাঠাবে না।"
              else -> "seconds until this closes. Nothing is sent by itself."
            },
            seconds = ((left + 999) / 1000).toInt(),
            remaining = left / ShakeSos.ANSWER_WINDOW_MS.toFloat(),
            isBangla = isBangla,
            okTag = "btn_shake_ok",
            helpTag = "btn_shake_sos",
            helpLabel = if (isBangla) "না, SOS পাঠান" else "No, send SOS",
            onOk = { ShakeSos.answer(this, open.id, isOk = true) },
            onHelp = { ShakeSos.answer(this, open.id, isOk = false) }
          )
        }
      }
    }
  }
}
