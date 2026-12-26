package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Timer
import com.example.ui.design.SosSun
import com.example.ui.theme.Mood
import com.example.ui.theme.Sky
import com.example.ui.theme.SkyState
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.sms.SmsDispatchReport
import com.example.core.sms.SmsRecipientReport
import com.example.domain.model.EmergencyContact
import com.example.domain.model.EmergencyStatus
import com.example.domain.model.GeoLocation
import com.example.features.auth.WelcomeLayout
import com.example.features.contacts.CircleLayout
import com.example.features.emergency.EmergencyLayout
import com.example.features.emergency.EmergencyUiState
import com.example.features.emergency.PinSheet
import com.example.features.home.HomeLayout
import com.example.features.home.Reach
import com.example.features.home.Situation
import com.example.features.toolshub.ToolsHubScreen
import com.example.ui.patterns.AreYouOkLayout
import com.example.ui.patterns.DisasterLayout
import com.example.ui.patterns.DisasterNotice
import com.example.ui.patterns.DraftLayout
import com.example.ui.patterns.Finding
import com.example.ui.patterns.MedicalCard
import com.example.ui.patterns.MedicalCardFace
import com.example.ui.design.DockItem
import com.example.ui.design.HoldToSend
import com.example.ui.design.SosDock
import com.example.ui.theme.RamisaTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the real screens to build/showcase so the design can be reviewed without a device. All people are invented. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7, sdk = [34])
class DesignShowcaseTest {
  @get:Rule val rule = createComposeRule()

  private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f, mood: Mood = Mood.Rani, hold: Float = 0f, content: @Composable () -> Unit) {
    rule.mainClock.autoAdvance = false
    rule.setContent {
      val d = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { RamisaTheme(darkTheme = dark) { Sky(state = remember { SkyState(mood).apply { this.hold = hold } }) { content() } } }
    }
    rule.mainClock.advanceTimeBy(1_600)
    rule.onRoot().captureRoboImage("build/showcase/$name.png")
  }

  private val people = listOf(
    EmergencyContact("1", "Amma Rahman", "+8801711000001", "Mother", 1),
    EmergencyContact("2", "Rafi Ahmed", "+8801711000002", "Brother", 2),
    EmergencyContact("3", "Nusrat Jahan", "+8801711000003", "Friend", 3)
  )
  private val here = GeoLocation(23.8103, 90.4125, "Dhanmondi 27, Dhaka", 12f, System.currentTimeMillis())
  private val names = people.map { it.name }
  private val situations = listOf(
    Situation("I’m heading out", "আমি বের হচ্ছি", "a", Mood.Way, Icons.Outlined.Route) {},
    Situation("Check on me in a while", "একটু পরে আমার খোঁজ নিন", "b", Mood.Beguni, Icons.Outlined.Timer) {}
  )

  @Composable private fun shell(selected: String, content: @Composable () -> Unit) = Scaffold(containerColor = Color.Transparent, bottomBar = {
    SosDock(
      listOf(
        DockItem("home", "Home", Icons.Outlined.Home, Icons.Filled.Home), DockItem("people", "People", Icons.Outlined.Group, Icons.Filled.Group),
        DockItem("tools", "More", Icons.Outlined.GridView, Icons.Filled.GridView)
      ), selected, {}, {}, {}, "", "", showSos = selected != "home"
    )
  }) { pad -> Box(Modifier.padding(pad)) { content() } }

  @Test fun home_ready() = shot("01_home_ready") { shell("home") { HomeLayout(false, Reach(names), situations) } }
  @Test fun home_empty() = shot("02_home_empty") { shell("home") { HomeLayout(false, Reach(emptyList(), canSend = false, hasLocation = false), situations) } }
  @Test fun home_bangla() = shot("03_home_bangla") { shell("home") { HomeLayout(true, Reach(listOf("আম্মা", "রাফি আহমেদ"), canSend = false), situations) } }
  @Test fun home_dark_trip() = shot("04_home_dark_trip", dark = true) { shell("home") { HomeLayout(false, Reach(names), situations, activeJourney = "Dhanmondi 27 → Uttara Sector 7 · DHA-GA 12-3456") } }
  @Test fun home_large_text() = shot("05_home_large_text", fontScale = 1.6f) { shell("home") { HomeLayout(false, Reach(names, hasLocation = false), situations) } }

  @Composable private fun sos(state: EmergencyUiState, bangla: Boolean = false) = EmergencyLayout(state, bangla)
  private val armed = EmergencyUiState(emergencyContacts = people, location = here, locationLabel = here.addressName, isSmsPermissionGranted = true, primaryContact = people[0])
  @Test fun sos_ready() = shot("10_sos_ready", mood = Mood.Alarm) { sos(armed) }
  @Test fun sos_nobody() = shot("11_sos_nobody", mood = Mood.Alarm) { sos(EmergencyUiState()) }
  @Test fun sos_active() = shot("12_sos_active", mood = Mood.Alarm) {
    fun r(i: Int, sent: Int, delivered: Int) = SmsRecipientReport(people[i].id, people[i].name, 1, sent, delivered, 0, false, emptyList())
    sos(armed.copy(
      status = EmergencyStatus.CONTACTS_NOTIFIED, emergencyEventId = "SOS-1", elapsedSeconds = 74, contactsNotifiedCount = 2, deliveredCount = 1,
      lastReport = SmsDispatchReport(3, 2, names.take(2), emptyList(), "", true, eventId = "SOS-1", pendingCount = 1, deliveredCount = 1, recipientReports = listOf(r(0, 1, 1), r(1, 1, 0), r(2, 0, 0)))
    ))
  }
  @Test fun sos_bangla() = shot("13_sos_bangla", mood = Mood.Alarm) { sos(armed, bangla = true) }
  private fun allDelivered() = people.map { SmsRecipientReport(it.id, it.name, 1, 1, 1, 0, false, emptyList()) }
  @Test fun sos_everyone_knows() = shot("15_sos_known", mood = Mood.Known) {
    sos(armed.copy(
      status = EmergencyStatus.CONTACTS_NOTIFIED, emergencyEventId = "SOS-1", elapsedSeconds = 74, contactsNotifiedCount = 3, deliveredCount = 3,
      lastReport = SmsDispatchReport(3, 3, names, emptyList(), "", true, eventId = "SOS-1", deliveredCount = 3, recipientReports = allDelivered())
    ))
  }
  @Test fun home_holding() = shot("14_home_holding", hold = 0.55f) { shell("home") { HomeLayout(false, Reach(names), situations, previewHold = 0.55f) } }

  @Test fun welcome() = shot("20_welcome") { WelcomeLayout(isBangla = false, onLanguage = {}) }
  @Test fun welcome_bangla() = shot("21_welcome_bangla") { WelcomeLayout(isBangla = true, onLanguage = {}) }
  @Test fun tools() = shot("30_tools") { shell("tools") { ToolsHubScreen(onNavigate = {}, onTriggerSos = {}) } }
  @Test fun people() = shot("40_people") { shell("people") { CircleLayout(people + EmergencyContact("4", "Shirin Akter", "+8801711000004", "Sister", 4, smsEnabled = false), 7, isBangla = false) } }

  @Test fun medical() = shot("60_medical") { MedicalCardFace(MedicalCard("Nadia Karim", "27", "O−", "Penicillin", "Salbutamol inhaler", "Asthma")) }
  @Test fun cyclone() = shot("61_cyclone") {
    DisasterLayout(DisasterNotice("Go to the shelter now.", "Cox’s Bazar coast", "Sample alert, Cyclone Preparedness Programme", "14:20", listOf("Take water, medicines and your phone charger.", "Help older people and children leave first.", "Turn off gas and electricity."), flags = 3), false)
  }
  @Test fun draft() = shot("62_ai_draft") {
    DraftLayout("This looks like a scam.", "Your bKash account will be closed today. Send your PIN to 01XXXXXXXXX to keep it.", listOf(
      Finding("Send your PIN", "No bank or wallet ever asks for a PIN."), Finding("will be closed today", "Rushing you is how scams work.")
    ), "Don’t reply and don’t send money.", false, false, "Yes, save it as evidence")
  }
  @Test fun are_you_ok() = shot("63_are_you_ok") { AreYouOkLayout("That felt like a crash.", "then Ramisa opens the SOS screen. It won’t send by itself.", 9, 0.6f, false) }
  @Test fun are_you_ok_shake() = shot("64_are_you_ok_shake") { AreYouOkLayout("That felt like a shake.", "seconds until SOS goes to your people.", 42, 0.7f, false, helpLabel = "No, send SOS") }

  // Screens that were not redrawn: they must stay readable with only the new theme, day and night.
  @Composable private fun legacy(i: Int) = when (i) {
    0 -> com.example.features.timer.SafetyTimerScreen(com.example.features.timer.SafetyTimerViewModel(), onNavigateBack = {}, onTriggerSos = {})
    1 -> com.example.features.journey.SafeJourneyScreen(com.example.features.journey.JourneyViewModel(androidx.test.core.app.ApplicationProvider.getApplicationContext()), onNavigateBack = {}, onTriggerSos = {})
    2 -> com.example.features.guide.SafetyGuideScreen(com.example.features.guide.SafetyGuideViewModel(), onNavigateBack = {})
    else -> com.example.features.cyber.CyberCrimeSupportScreen(com.example.features.cyber.CyberCrimeViewModel(), onNavigateBack = {})
  }
  @Test fun legacy_timer() = shot("70_timer") { legacy(0) }
  @Test fun legacy_timer_dark() = shot("71_timer_dark", dark = true) { legacy(0) }
  @Test fun legacy_journey() = shot("72_journey") { legacy(1) }
  @Test fun legacy_journey_dark() = shot("73_journey_dark", dark = true) { legacy(1) }
  @Test fun legacy_guide_dark() = shot("74_guide_dark", dark = true) { legacy(2) }
  @Test fun legacy_cyber() = shot("75_cyber") { legacy(3) }
  @Test fun legacy_cyber_dark() = shot("76_cyber_dark", dark = true) { legacy(3) }

  // The merged feature screens, with their real view models.
  private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
  @Test fun feature_disaster() = shot("80_disaster") { com.example.features.safetytools.DisasterAlertsScreen(com.example.features.safetytools.DisasterAlertsViewModel(), onNavigateBack = {}, onOpenSos = {}) }
  @Test fun feature_breakdown() = shot("81_breakdown") { com.example.features.safetytools.BreakdownAssistanceScreen(com.example.features.safetytools.BreakdownAssistanceViewModel(app), onNavigateBack = {}) }
  @Test fun feature_missing() = shot("82_missing_person") { com.example.features.safetytools.MissingPersonScreen(com.example.features.safetytools.MissingPersonViewModel(), onNavigateBack = {}) }
  @Test fun feature_voice() = shot("83_voice_report") { com.example.features.safetytools.VoiceToReportScreen(com.example.features.safetytools.VoiceToReportViewModel(app), onNavigateBack = {}) }
  @Test fun feature_assistant() = shot("84_assistant") { com.example.features.safetytools.VerifiedAssistantScreen(com.example.features.safetytools.VerifiedAssistantViewModel(), onNavigateBack = {}) }
  @Test fun feature_after() = shot("85_after") { com.example.features.safetytools.PostIncidentSupportScreen(onNavigateBack = {}) }

  /** A brush or a change of mind must never send. A completed hold sends once, even from a shaking hand. */
  @Test fun only_a_completed_hold_sends() {
    var sent = 0
    rule.mainClock.autoAdvance = false
    rule.setContent {
      RamisaTheme {
        // Same situation as the SOS screen: the target sits inside a scrolling page.
        Column(Modifier.fillMaxWidth().height(400.dp).verticalScroll(rememberScrollState())) {
          HoldToSend({ sent++ }, Modifier.testTag("hold"), onTap = {}) { p -> SosSun(p, 240.dp) {} }
          Spacer(Modifier.height(900.dp))
        }
      }
    }
    rule.mainClock.advanceTimeBy(100)
    fun press(millis: Long, drift: Float = 0f, slideOff: Boolean = false) {
      val steps = 10
      rule.onNodeWithTag("hold").performTouchInput { down(center) }
      repeat(steps) { i ->
        rule.mainClock.advanceTimeBy(millis / steps)
        if (drift != 0f) rule.onNodeWithTag("hold").performTouchInput { moveBy(Offset(0f, if (i % 2 == 0) drift else -drift)) }
        if (slideOff && i == 3) rule.onNodeWithTag("hold").performTouchInput { moveTo(Offset(center.x, height * 2f)) }
      }
      rule.onNodeWithTag("hold").performTouchInput { up() }
      rule.mainClock.advanceTimeBy(1_000)
    }
    press(80)
    press(900)
    press(2_000, slideOff = true)
    assertEquals("released early or slid off", 0, sent)
    press(2_000)
    assertEquals("steady hold", 1, sent)
    press(2_000, drift = 80f)
    assertEquals("shaking hold", 2, sent)
  }

  /** Turning off system animations must never turn the 1.5 s SOS hold into an instant accidental tap. */
  @Test fun pin_sheet_enables_confirm_when_no_pin_exists_and_requires_digits_when_set() {
    var confirmed = 0
    rule.setContent {
      RamisaTheme {
        PinSheet(
          pin = "",
          error = null,
          hasPin = false,
          isBangla = false,
          onPin = {},
          onConfirm = { confirmed++ },
          onDismiss = {}
        )
      }
    }
    rule.onNodeWithTag("resolve_no_pin_notice").assertExists()
    rule.onNodeWithTag("dialog_btn_confirm_resolve").assertIsEnabled().performClick()
    assertEquals(1, confirmed)
  }

  @Test fun pin_sheet_disables_confirm_until_digits_entered_when_pin_configured() {
    rule.setContent {
      RamisaTheme {
        PinSheet(
          pin = "",
          error = null,
          hasPin = true,
          isBangla = false,
          onPin = {},
          onConfirm = {},
          onDismiss = {}
        )
      }
    }
    rule.onNodeWithTag("dialog_btn_confirm_resolve").assertIsNotEnabled()
  }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7, sdk = [34])
class HoldToSendZeroScaleTest {
  @get:Rule val rule = createComposeRule(effectContext = object : MotionDurationScale { override val scaleFactor = 0f })

  @Test fun hold_still_waits_full_duration_when_animations_disabled() {
    var sent = 0
    rule.mainClock.autoAdvance = false
    rule.setContent {
      RamisaTheme {
        HoldToSend({ sent++ }, Modifier.testTag("hold_zero"), onTap = {}) { p -> SosSun(p, 240.dp) {} }
      }
    }
    rule.mainClock.advanceTimeBy(100)
    rule.onNodeWithTag("hold_zero").performTouchInput { down(center) }
    rule.mainClock.advanceTimeBy(600)
    rule.onNodeWithTag("hold_zero").performTouchInput { up() }
    rule.mainClock.advanceTimeBy(500)
    assertEquals("short tap with animation scale 0 must not send", 0, sent)

    rule.onNodeWithTag("hold_zero").performTouchInput { down(center) }
    rule.mainClock.advanceTimeBy(1_700)
    rule.onNodeWithTag("hold_zero").performTouchInput { up() }
    assertEquals("full hold with animation scale 0 must send", 1, sent)
  }
}
