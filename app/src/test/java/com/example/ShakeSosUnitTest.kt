package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.core.sensor.ShakeCheckReceiver
import com.example.core.sensor.ShakeClassifier
import com.example.core.sensor.ShakeClassifier.Verdict
import com.example.core.sensor.ShakeSos
import com.example.core.sms.SmsDispatchReport
import com.example.features.lockscreen.LockScreenSosManager
import com.example.features.shake.ShakeCheckActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShakeSosUnitTest {
  @get:Rule val compose = createEmptyComposeRule()

  private val app: Application = ApplicationProvider.getApplicationContext()
  private val notifications get() = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
  private val sent = CopyOnWriteArrayList<String>()
  private val realSend = ShakeSos.send

  @Before fun setUp() {
    ShakeSos.resetForTest()
    ShakeSos.send = { _, note, id ->
      sent += note
      SmsDispatchReport(1, 1, listOf("A"), emptyList(), "", true, eventId = id, statusSummary = "ok", isTerminal = true)
    }
  }

  @After fun tearDown() { ShakeSos.resetForTest(); ShakeSos.send = realSend }

  // ── Classifier ──

  /** Peaks in g, [gapMs] apart, sampled every 50 ms with stillness between and after. */
  private fun verdicts(vararg peaks: Float, gapMs: Long = 600): List<Verdict> {
    val classifier = ShakeClassifier()
    val end = peaks.size * gapMs + 4_000
    return (0..end step 50).mapNotNull { t ->
      val g = if (t % gapMs == 0L) peaks.getOrElse((t / gapMs).toInt()) { 1f } else 1f
      classifier.onSample(g, t, 2.7f).takeIf { it != Verdict.NONE }
    }
  }

  @Test fun threeHardShakes_areClear() = assertEquals(listOf(Verdict.CLEAR), verdicts(3f, 3.2f, 3f))
  @Test fun oneHardAndTwoSofter_isLikely() = assertEquals(listOf(Verdict.LIKELY), verdicts(2.2f, 3f, 2.2f))
  @Test fun dropAndBounce_isUnsure() = assertEquals(listOf(Verdict.UNSURE), verdicts(5f, 3f))
  @Test fun onlySoftShakes_areUnsure() = assertEquals(listOf(Verdict.UNSURE), verdicts(2.2f, 2.2f, 2.2f, 2.2f))
  @Test fun singleKnockOrWalking_isIgnored() {
    assertEquals(emptyList<Verdict>(), verdicts(5f))
    assertEquals(emptyList<Verdict>(), verdicts(*FloatArray(30) { 1.7f }))
  }
  @Test fun longSteadyMovement_neverCountsAsLikely() {
    assertEquals(emptyList<Verdict>(), verdicts(*FloatArray(30) { 2.2f }))
    assertEquals(listOf(Verdict.UNSURE), verdicts(*FloatArray(30) { if (it == 9) 3f else 2.2f }))
  }
  @Test fun peakJustAfterSoftCrossing_countsAsHard() {
    val classifier = ShakeClassifier()
    val seen = (0..6_000L step 50).map { t ->
      val g = when { t > 1_200 -> 1f; t % 600 == 0L -> 2.2f; t == 650L -> 3f; else -> 1f }
      classifier.onSample(g, t, 2.7f)
    }
    assertTrue(Verdict.LIKELY in seen)
  }

  // ── Asking and sending ──

  private fun passTime(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
  private fun waitForSend(count: Int) {
    val until = System.nanoTime() + 3_000_000_000L
    while (sent.size < count && System.nanoTime() < until) Thread.sleep(10)
    Thread.sleep(100)
    assertEquals(count, sent.size)
  }

  @Test fun clearShake_sendsOnce_andOpensSosScreen() {
    ShakeSos.onClearShake(app)
    ShakeSos.onClearShake(app)
    waitForSend(1)
    val opened = shadowOf(app).nextStartedActivity
    assertEquals(MainActivity::class.java.name, opened.component?.className)
    assertTrue(opened.getBooleanExtra(LockScreenSosManager.EXTRA_OPEN_EMERGENCY, false))
  }

  @Test fun noAnswerToGoodShake_sendsAfterAMinute_notBefore() {
    ShakeSos.ask(app, sendsIfSilent = true)
    val question = notifications.allNotifications.single()
    assertNotNull(question.fullScreenIntent)
    assertEquals(2, question.actions.size)
    passTime(59)
    waitForSend(0)
    passTime(2)
    waitForSend(1)
    assertNull(ShakeSos.pending.value)
  }

  @Test fun noAnswerToWeakShake_sendsNothing() {
    ShakeSos.ask(app, sendsIfSilent = false)
    passTime(61)
    waitForSend(0)
    assertNull(ShakeSos.pending.value)
  }

  @Test fun okButton_cancels() {
    ShakeSos.ask(app, sendsIfSilent = true)
    press(ok = true)
    passTime(120)
    waitForSend(0)
    assertEquals(0, notifications.size())
  }

  @Test fun noButton_sendsNow_evenForWeakShake_andOnlyOnce() {
    ShakeSos.ask(app, sendsIfSilent = false)
    val id = ShakeSos.pending.value!!.id
    press(ok = false)
    ShakeSos.answer(app, id, isOk = false)
    passTime(61)
    waitForSend(1)
  }

  @Test fun clearShakeWhileAsking_sendsOnce() {
    ShakeSos.ask(app, sendsIfSilent = true)
    ShakeSos.onClearShake(app)
    passTime(61)
    waitForSend(1)
  }

  @Test fun questionNobodyCouldSee_doesNotSend() {
    notifications.setNotificationsEnabled(false)
    ShakeSos.ask(app, sendsIfSilent = true)
    passTime(61)
    waitForSend(0)
  }

  @Test fun screen_noSendsSos() {
    ShakeSos.ask(app, sendsIfSilent = true)
    ActivityScenario.launch(ShakeCheckActivity::class.java).use {
      compose.onNodeWithTag("btn_shake_sos").performScrollTo().performClick()
      waitForSend(1)
    }
  }

  private fun press(ok: Boolean) {
    val action = notifications.allNotifications.single().actions[if (ok) 0 else 1]
    ShakeCheckReceiver().onReceive(app, shadowOf(action.actionIntent).savedIntent)
  }
}
