package com.example

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.sms.EmergencySmsDispatcher
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HackathonFeaturesEmulatorTest {
  @get:Rule val compose = createAndroidComposeRule<MainActivity>()

  /** Home asks for this once; the system dialog would cover the screens under test. */
  @Before fun allowNotifications() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val instrumentation = InstrumentationRegistry.getInstrumentation()
      instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  private val capturePreviews
    get() = InstrumentationRegistry.getArguments().getString("capturePreviews") == "true"

  @Test fun allNewHackathonToolsOpenAndInteractiveFlowsWorkWithoutAutoSms() {
    enterHomeAsGuest()
    val initialSmsReports = EmergencySmsDispatcher.reports.value.keys

    // Open ToolsHub
    compose.onNodeWithTag("btn_all_tools").performScrollTo().performClick()
    waitFor("route_tools_hub")

    // 1. Medical Emergency Mode (plus verify ToolsHub Info sheet displays)
    waitFor("search_tools", "search_before_details")
    compose.onNodeWithTag("search_tools").performTextReplacement("Medical emergency card")
    compose.onNodeWithTag("search_tools").performImeAction()
    Espresso.closeSoftKeyboard()
    waitFor("details_medical_emergency_mode")
    compose.onNodeWithTag("details_medical_emergency_mode").performClick()
    waitFor("tool_details_sheet")
    Espresso.pressBack()
    waitFor("route_tools_hub")
    openToolFromHub("Medical emergency card", "tool_medical_emergency", "route_medical_emergency_mode")
    waitFor("card_medical_emergency")
    capturePreview("medical")
    backToToolsHub()

    // 2. AI Crash Detection (verify dismiss does NOT trigger SOS, confirm opens SOS review without sending SMS)
    openToolFromHub("AI crash detection", "tool_crash_detection", "route_crash_detection")
    scrollAndWait("btn_simulate_crash")
    compose.onNodeWithTag("btn_simulate_crash").performClick()
    waitFor("dialog_crash_confirmation")
    capturePreview("crash")
    compose.onNodeWithTag("dismiss_crash_prompt").performClick()
    waitFor("crash_detection_screen")
    scrollAndWait("btn_simulate_crash")
    compose.onNodeWithTag("btn_simulate_crash").performClick()
    waitFor("dialog_crash_confirmation")
    compose.onNodeWithTag("confirm_crash_open_sos").performClick()
    waitFor("route_emergency")
    assertEquals(initialSmsReports, EmergencySmsDispatcher.reports.value.keys)
    Espresso.pressBack()
    waitFor("route_crash_detection")
    backToToolsHub()

    // 3. Fire & Disaster Alerts
    openToolFromHub("Fire & disaster alerts", "tool_disaster_alerts", "route_disaster_alerts")
    scrollAndWait("chip_disaster_fire")
    compose.onNodeWithTag("chip_disaster_fire").performClick()
    scrollAndWait("card_disaster_alert_fire_dhaka_1")
    capturePreview("disaster")
    compose.onNodeWithTag("card_disaster_alert_fire_dhaka_1").performClick()
    waitFor("dialog_disaster_detail")
    Espresso.pressBack()
    waitFor("disaster_alerts_screen")
    backToToolsHub()

    // 4. Vehicle Breakdown Assistance
    openToolFromHub("Vehicle breakdown help", "tool_breakdown_assistance", "route_breakdown_assistance")
    scrollAndWait("input_breakdown_vehicle")
    compose.onNodeWithTag("input_breakdown_vehicle").performTextInput("White sedan DHA-1234")
    Espresso.closeSoftKeyboard()
    scrollAndWait("btn_breakdown_generate")
    compose.onNodeWithTag("btn_breakdown_generate").performClick()
    scrollAndWait("card_breakdown_result")
    capturePreview("breakdown")
    backToToolsHub()

    // 5. Missing Person Mode
    openToolFromHub("Missing person alert", "tool_missing_person", "route_missing_person")
    scrollAndWait("btn_missing_sample")
    compose.onNodeWithTag("btn_missing_sample").performClick()
    scrollAndWait("btn_missing_generate")
    compose.onNodeWithTag("btn_missing_generate").performClick()
    scrollAndWait("card_missing_documents")
    capturePreview("missing_person")
    backToToolsHub()

    // 6. Voice-to-Report (Bangla sample)
    openToolFromHub("Voice-to-incident report", "tool_voice_to_report", "route_voice_to_report")
    scrollAndWait("btn_voice_sample_bn")
    compose.onNodeWithTag("btn_voice_sample_bn").performClick()
    scrollAndWait("btn_voice_generate")
    compose.onNodeWithTag("btn_voice_generate").performClick()
    scrollAndWait("card_voice_report")
    capturePreview("voice_report")
    backToToolsHub()

    // 7. Multimodal Hazard Detection + handoff banner on Safety Map
    openToolFromHub("Photo & text hazard check", "tool_multimodal_hazard", "route_multimodal_hazard")
    scrollAndWait("chip_mm_fire")
    compose.onNodeWithTag("chip_mm_fire").performClick()
    scrollAndWait("btn_mm_analyze")
    compose.onNodeWithTag("btn_mm_analyze").performClick()
    scrollAndWait("card_mm_result")
    capturePreview("multimodal")
    scrollAndWait("btn_mm_open_map")
    compose.onNodeWithTag("btn_mm_open_map").performClick()
    waitFor("route_danger_map")
    waitFor("banner_multimodal_draft")
    compose.onNodeWithTag("btn_dismiss_multimodal_draft").performClick()
    Espresso.pressBack()
    waitFor("route_multimodal_hazard")
    backToToolsHub()

    // 8. Verified Emergency Assistant (RAG)
    openToolFromHub("Verified emergency assistant", "tool_verified_assistant", "route_verified_assistant")
    scrollAndWait("btn_assistant_suggestion_0")
    compose.onNodeWithTag("btn_assistant_suggestion_0").performClick()
    scrollAndWait("card_assistant_answer")
    capturePreview("verified_rag")
    backToToolsHub()

    // 9. Incident Classifier (5 domains)
    openToolFromHub("Incident domain classifier", "tool_incident_classifier", "route_incident_classifier")
    scrollAndWait("btn_classifier_sample_4")
    compose.onNodeWithTag("btn_classifier_sample_4").performClick()
    scrollAndWait("btn_classifier_guidance")
    compose.onNodeWithTag("btn_classifier_guidance").performClick()
    scrollAndWait("card_classifier_guidance")
    capturePreview("classifier")
    backToToolsHub()

    // 10. Evidence Analyzer & Organizer
    openToolFromHub("Evidence organizer", "tool_evidence_analyzer", "route_evidence_analyzer")
    scrollAndWait("btn_evidence_load_samples")
    compose.onNodeWithTag("btn_evidence_load_samples").performClick()
    scrollAndWait("btn_evidence_generate")
    compose.onNodeWithTag("btn_evidence_generate").performClick()
    scrollAndWait("card_evidence_bundle")
    capturePreview("evidence")
    backToToolsHub()

    // 11. Offline Emergency Mode
    openToolFromHub("Offline emergency toolkit", "tool_offline_emergency", "route_offline_emergency")
    waitFor("card_offline_status")
    scrollAndWait("card_offline_medical")
    scrollAndWait("card_offline_guide_vk_fire")
    capturePreview("offline")
    backToToolsHub()

    // 12. Post-Incident Assistance
    openToolFromHub("After-incident support", "tool_post_incident", "route_post_incident")
    scrollAndWait("check_post_incident_0")
    compose.onNodeWithTag("check_post_incident_0").performClick()
    scrollAndWait("chip_post_incident_legal")
    compose.onNodeWithTag("chip_post_incident_legal").performClick()
    capturePreview("post_incident")
    backToToolsHub()

    // 13. Bangla Distress Detection inside Threat Guard
    openToolFromHub("Sound monitor (YAMNet)", "tool_threat_guard", "route_threat_guard")
    scrollAndWait("btn_distress_sample_bn")
    compose.onNodeWithTag("btn_distress_sample_bn").performClick()
    waitFor("dialog_distress_confirmation")
    capturePreview("bangla_distress")
    compose.onNodeWithTag("cancel_distress_sos").performClick()
    scrollAndWait("card_bangla_distress")
    backToToolsHub()

    // 14. Expanded Nearby Emergency Services (Fire, Shelter, Pharmacy) in DangerMap -> Safe Places
    openToolFromHub("Safety map & safe places", "tool_danger_map", "route_danger_map")
    waitFor("tab_map_safe_places")
    compose.onNodeWithTag("tab_map_safe_places").performClick()
    waitFor("row_place_filters")
    listOf("chip_place_fire_service", "chip_place_shelter", "chip_place_pharmacy").forEach { chipTag ->
      compose.onNodeWithTag("row_place_filters").performScrollToNode(hasTestTag(chipTag))
      compose.onNodeWithTag(chipTag).performClick()
    }
    capturePreview("safe_places")
    backToToolsHub()

    // Confirm zero autonomous SMS were ever dispatched during all flows
    assertEquals(initialSmsReports, EmergencySmsDispatcher.reports.value.keys)
  }

  private fun enterHomeAsGuest() {
    compose.waitUntil(timeoutMillis = 15_000) {
      exists("btn_welcome_guest") || exists("route_home")
    }
    if (exists("btn_welcome_guest")) compose.onNodeWithTag("btn_welcome_guest").performClick()
    waitFor("sos_button")
  }

  private fun openToolFromHub(label: String, toolTag: String, routeTag: String) {
    waitFor("search_tools", "search_before_$routeTag")
    compose.onNodeWithTag("search_tools").performTextReplacement(label)
    compose.onNodeWithTag("search_tools").performImeAction()
    Espresso.closeSoftKeyboard()
    waitFor(toolTag, "find_$routeTag")
    compose.onNodeWithTag(toolTag).performClick()
    waitFor(routeTag, "open_$routeTag")
  }

  private fun backToToolsHub() {
    Espresso.closeSoftKeyboard()
    Espresso.pressBack()
    waitFor("route_tools_hub")
  }

  private fun exists(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

  private fun scrollAndWait(tag: String, step: String = tag) {
    try {
      compose.waitUntil(timeoutMillis = 10_000) { exists(tag) }
      compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
    } catch (t: Throwable) {
      val tree = runCatching { compose.onRoot(useUnmergedTree = true).printToString() }.getOrElse { it.toString() }
      throw AssertionError("Failed at step=$step scrolling to tag=$tag. Tree:\n${tree.take(2500)}", t)
    }
  }

  private fun waitFor(tag: String, step: String = tag) {
    try {
      compose.waitUntil(timeoutMillis = 10_000) { exists(tag) }
      compose.onNodeWithTag(tag).assertIsDisplayed()
    } catch (t: Throwable) {
      val tree = runCatching { compose.onRoot(useUnmergedTree = true).printToString() }.getOrElse { it.toString() }
      throw AssertionError("Failed at step=$step waiting for tag=$tag. Tree:\n${tree.take(2500)}", t)
    }
  }

  private fun capturePreview(name: String) {
    if (!capturePreviews) return
    compose.waitForIdle()
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.waitForIdleSync()
    SystemClock.sleep(300)
    val screenshot = instrumentation.uiAutomation.takeScreenshot() ?: return
    File(instrumentation.targetContext.cacheDir, "ramisa-preview-$name.png").outputStream().use {
      screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
    }
    screenshot.recycle()
  }
}
