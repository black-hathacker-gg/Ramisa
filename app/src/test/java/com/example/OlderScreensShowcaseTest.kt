package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import org.junit.After
import org.junit.Before
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.Mood
import com.example.ui.theme.MoodTheme
import com.example.ui.theme.RamisaTheme
import com.example.ui.theme.Sky
import com.example.ui.theme.SkyState
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screens that kept their old layout. They sit on the coloured sky now, so they are rendered here to check that they still read.
 * The map is missing: MapLibre needs a real device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7, sdk = [34])
class OlderScreensShowcaseTest {
  @get:Rule val rule = createComposeRule()

  /** The encrypted database needs a native library that only exists on a phone, so an in-memory one takes its place. */
  private fun database() = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
  @Before fun useMemory() = database().set(null, Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).allowMainThreadQueries().build())
  @After fun forget() { (database().get(null) as AppDatabase).close(); database().set(null, null) }

  private fun shot(name: String, mood: Mood = Mood.Rani.quiet(), content: @Composable () -> Unit) {
    rule.mainClock.autoAdvance = false
    rule.setContent { RamisaTheme { Sky(state = remember { SkyState(mood) }) { content() } } }
    rule.mainClock.advanceTimeBy(1_600)
    rule.onRoot().captureRoboImage("build/showcase/$name.png")
  }

  @Test fun login() = shot("90_login") { com.example.features.auth.LoginScreen(viewModel(), {}, {}, {}) }
  @Test fun register() = shot("91_register") { com.example.features.auth.RegisterScreen(viewModel(), {}, {}, {}) }
  @Test fun settings() = shot("92_settings", Mood.Rani) { com.example.features.settings.SettingsScreen(viewModel(), {}, {}, {}, {}) }
  @Test fun profile() = shot("93_profile") { com.example.features.profile.ProfileScreen(viewModel(), {}) }
  @Test fun history() = shot("94_history") { com.example.features.history.HistoryScreen(viewModel(), {}) }
  @Test fun fake_call() = shot("95_fake_call", Mood.Beguni.quiet()) { com.example.features.fakecall.FakeCallScreen(viewModel(), {}) }
  @Test fun guide() = shot("96_guide") { com.example.features.guide.SafetyGuideScreen(viewModel(), {}) }
  @Test fun threat() = shot("97_threat") { com.example.features.threat.ThreatGuardScreen(viewModel(), {}, {}) }
  @Test fun community() = shot("98_community") { com.example.features.community.CommunitySafetyScreen(viewModel(), {}) }
  @Test fun hardware() = shot("99_hardware") { com.example.features.hardware.HardwareTriggerScreen(viewModel(), {}, {}) }
  @Test fun mesh() = shot("a0_mesh") { com.example.features.mesh.MeshNetworkScreen(viewModel(), {}) }
  @Test fun siren() = shot("a1_siren") { com.example.features.siren.SirenStrobeScreen(viewModel(), {}) }
  @Test fun legal() = shot("a2_legal") { com.example.features.legalaid.LegalAidScreen(viewModel(), {}) }
  @Test fun lock_screen() = shot("a3_lockscreen") { com.example.features.lockscreen.LockScreenSosScreen(viewModel(), {}, {}) }
  @Test fun battery() = shot("a4_battery") { com.example.features.battery.BatteryPingScreen({}, viewModel()) }
  @Test fun medical_mode() = shot("a6_medical_mode") { com.example.features.safetytools.MedicalEmergencyModeScreen(viewModel = viewModel(), onNavigateBack = {}, onOpenSos = {}) }
  @Test fun crash() = shot("a7_crash") { com.example.features.safetytools.CrashDetectionScreen(viewModel = viewModel(), onNavigateBack = {}, onTriggerSos = {}) }

  /** The disguise has to look like an ordinary calculator, so the app puts a plain grey behind it. */
  @Test fun calculator() = shot("a8_calculator") { Box(Modifier.fillMaxSize().background(Color(0xFFF4F4F6))) { MoodTheme(Mood.Plain) { com.example.features.stealth.StealthModeScreen(viewModel(), {}, {}) } } }

  @Test fun emergency_resolves_without_pin_and_resets_active_state() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    com.example.data.repository.AppSessionManager.logout()
    val vm = com.example.features.emergency.EmergencyViewModel(app)
    fun idleMain() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    vm.triggerSos(com.example.domain.model.TriggerType.SOS_BUTTON, "Test note")
    rule.waitUntil(timeoutMillis = 5_000) {
      idleMain()
      vm.uiState.value.emergencyEventId.isNotBlank()
    }

    vm.showResolveDialog(true)
    var resolvedCallback = false
    vm.resolveEmergency { resolvedCallback = true }
    rule.waitUntil(timeoutMillis = 5_000) {
      idleMain()
      resolvedCallback
    }

    org.junit.Assert.assertFalse(vm.uiState.value.hasSafetyPin)
    org.junit.Assert.assertEquals("", vm.uiState.value.emergencyEventId)
    org.junit.Assert.assertEquals(com.example.domain.model.EmergencyStatus.IDLE, vm.uiState.value.status)
    org.junit.Assert.assertNull(com.example.data.repository.EmergencyRepositoryImpl.shared.activeEmergency.value)
    val resolvedHistory = com.example.data.repository.EmergencyRepositoryImpl.shared.emergencyHistory.value
    org.junit.Assert.assertTrue(resolvedHistory.any { it.status == com.example.domain.model.EmergencyStatus.RESOLVED })
    kotlinx.coroutines.runBlocking { com.example.data.repository.EmergencyRepositoryImpl.shared.clearHistory() }
  }
}
