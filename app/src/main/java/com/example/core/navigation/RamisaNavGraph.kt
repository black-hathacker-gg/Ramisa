package com.example.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import com.example.ui.components.GlobalSmsConfirmationBanner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

import com.example.features.auth.AuthViewModel
import com.example.features.auth.LoginScreen
import com.example.features.auth.RegisterScreen
import com.example.features.auth.WelcomeScreen
import com.example.data.repository.AppSessionManager
import com.example.features.contacts.ContactsViewModel
import com.example.features.contacts.EmergencyContactsScreen
import com.example.features.emergency.EmergencyScreen
import com.example.features.emergency.EmergencyViewModel
import com.example.features.fakecall.FakeCallScreen
import com.example.features.fakecall.FakeCallViewModel
import com.example.features.guide.SafetyGuideScreen
import com.example.features.guide.SafetyGuideViewModel
import com.example.features.history.HistoryScreen
import com.example.features.battery.BatteryPingScreen
import com.example.features.battery.BatteryPingViewModel
import com.example.features.history.HistoryViewModel
import com.example.features.home.HomeScreen
import com.example.features.home.HomeViewModel
import com.example.features.community.CommunitySafetyScreen
import com.example.features.community.CommunityViewModel
import com.example.features.hardware.HardwareTriggerScreen
import com.example.features.hardware.HardwareTriggerViewModel
import com.example.features.mesh.MeshNetworkScreen
import com.example.features.mesh.MeshNetworkViewModel
import com.example.features.stealth.StealthModeScreen
import com.example.features.stealth.StealthModeViewModel
import com.example.features.siren.SirenStrobeScreen
import com.example.features.siren.SirenStrobeViewModel
import com.example.features.cyber.CyberCrimeSupportScreen
import com.example.features.cyber.CyberCrimeViewModel
import com.example.features.legalaid.LegalAidScreen
import com.example.features.legalaid.LegalAidViewModel
import com.example.features.timer.SafetyTimerScreen
import com.example.features.timer.SafetyTimerViewModel
import com.example.features.lockscreen.LockScreenSosScreen
import com.example.features.lockscreen.LockScreenSosViewModel
import com.example.features.map.DangerMapScreen
import com.example.features.map.DangerMapViewModel
import com.example.features.journey.JourneyViewModel
import com.example.features.journey.SafeJourneyScreen
import com.example.features.profile.ProfileScreen
import com.example.features.profile.ProfileViewModel
import com.example.features.settings.SettingsScreen
import com.example.features.settings.SettingsViewModel
import com.example.features.threat.ThreatGuardScreen
import com.example.features.threat.ThreatGuardViewModel
import com.example.features.toolshub.ToolsHubScreen
import com.example.features.safetytools.MedicalEmergencyModeScreen
import com.example.features.safetytools.MedicalEmergencyModeViewModel
import com.example.features.safetytools.CrashDetectionScreen
import com.example.features.safetytools.CrashDetectionViewModel
import com.example.features.safetytools.DisasterAlertsScreen
import com.example.features.safetytools.DisasterAlertsViewModel
import com.example.features.safetytools.BreakdownAssistanceScreen
import com.example.features.safetytools.BreakdownAssistanceViewModel
import com.example.features.safetytools.MissingPersonScreen
import com.example.features.safetytools.MissingPersonViewModel
import com.example.features.safetytools.OfflineEmergencyModeScreen
import com.example.features.safetytools.PostIncidentSupportScreen
import com.example.features.safetytools.VoiceToReportScreen
import com.example.features.safetytools.VoiceToReportViewModel
import com.example.features.safetytools.MultimodalHazardScreen
import com.example.features.safetytools.MultimodalHazardViewModel
import com.example.features.safetytools.VerifiedAssistantScreen
import com.example.features.safetytools.VerifiedAssistantViewModel
import com.example.features.safetytools.IncidentClassifierScreen
import com.example.features.safetytools.IncidentClassifierViewModel
import com.example.features.safetytools.EvidenceAnalyzerScreen
import com.example.features.safetytools.EvidenceAnalyzerViewModel
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
fun RamisaNavGraph(
  navController: NavHostController,
  modifier: Modifier = Modifier,
  startDestination: String = Screen.Welcome.route
) {
  val emergencyViewModel: EmergencyViewModel = viewModel()
  val authViewModel: AuthViewModel = viewModel()
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()


  val currentBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = currentBackStackEntry?.destination?.route

  val showBottomBar = primaryDestinations.any { it.screen.route == currentRoute }

  fun navigateToPrimary(screen: Screen) {
    if (currentRoute == screen.route) return
    navController.navigate(screen.route) {
      popUpTo(Screen.Home.route) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  Scaffold(
    modifier = modifier,
    bottomBar = {
      if (showBottomBar) {
        Column {
          HorizontalDivider()
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
          ) {
            primaryDestinations.forEach { destination ->
              NavigationBarItem(
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(if (isBangla) destination.banglaLabel else destination.label) },
                selected = currentRoute == destination.screen.route,
                onClick = { navigateToPrimary(destination.screen) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
              )
            }
          }
        }
      }
    }
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).testTag("route_$currentRoute")
      ) {
      // 0. Welcome Landing Screen
      composable(Screen.Welcome.route) {
        val authState by authViewModel.uiState.collectAsState()
        LaunchedEffect(authState.restoredSession) {
          if (authState.restoredSession) {
            navController.navigate(Screen.Home.route) {
              popUpTo(Screen.Welcome.route) { inclusive = true }
              launchSingleTop = true
            }
          }
        }
        WelcomeScreen(
          onNavigateToLogin = { navController.navigate(Screen.Login.route) },
          onNavigateToRegister = { navController.navigate(Screen.Register.route) },
          isLoading = authState.isLoading,
          errorMessage = authState.errorMessage,
          onContinueAsGuest = {
            authViewModel.loginAsGuest {
              navController.navigate(Screen.Home.route) {
                popUpTo(Screen.Welcome.route) { inclusive = true }
                launchSingleTop = true
              }
            }
          }
        )
      }

      // 1. Home Dashboard
      composable(Screen.Home.route) {
        val homeViewModel = androidx.lifecycle.viewmodel.compose.viewModel<HomeViewModel>()
        val context = LocalContext.current.applicationContext
        LaunchedEffect(homeViewModel, context) { homeViewModel.observeContacts(context) }
        HomeScreen(
          viewModel = homeViewModel,
          onNavigateToSafeJourney = { navController.navigate(Screen.SafeJourney.route) },
          onNavigateToContacts = { navController.navigate(Screen.EmergencyContacts.route) },
          onNavigateToHistory = { navController.navigate(Screen.History.route) },
          onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
          onNavigateToFakeCall = { navController.navigate(Screen.FakeCall.route) },
          onNavigateToCommunitySafety = { navController.navigate(Screen.CommunitySafety.route) },
          onNavigateToHardwareTrigger = { navController.navigate(Screen.HardwareTrigger.route) },
          onNavigateToSafetyTimer = { navController.navigate(Screen.SafetyTimer.route) },
          onNavigateToSafePlaces = { navController.navigate(Screen.DangerMap.route) },
          onNavigateToDangerMap = { navController.navigate(Screen.DangerMap.route) },
          onNavigateToGuides = { navController.navigate(Screen.SafetyGuide.route) },
          onNavigateToThreatGuard = { navController.navigate(Screen.ThreatGuard.route) },
          onNavigateToCyberGuard = { navController.navigate(Screen.CyberCrimeSupport.route) },
          onNavigateToTools = { navigateToPrimary(Screen.ToolsHub) },
          onTriggerSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      // 2. Login Screen
      composable(Screen.Login.route) {
        LoginScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<AuthViewModel>(),
          onLoginSuccess = {
            navController.navigate(Screen.Home.route) {
              popUpTo(Screen.Welcome.route) { inclusive = true }
            }
          },
          onNavigateToRegister = { navController.navigate(Screen.Register.route) },
          onContinueAsGuest = {
            navController.navigate(Screen.Home.route) {
              popUpTo(Screen.Welcome.route) { inclusive = true }
            }
          }
        )
      }

      // 3. Register Screen
      composable(Screen.Register.route) {
        RegisterScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<AuthViewModel>(),
          onRegisterSuccess = {
            navController.navigate(Screen.Home.route) {
              popUpTo(Screen.Welcome.route) { inclusive = true }
            }
          },
          onNavigateBack = { navController.popBackStack() },
          onNavigateToSignIn = {
            if (!navController.popBackStack(Screen.Login.route, inclusive = false)) {
              navController.navigate(Screen.Login.route) {
                popUpTo(Screen.Register.route) { inclusive = true }
              }
            }
          }
        )
      }

      // 4. User Profile Screen
      composable(Screen.Profile.route) {
        ProfileScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<ProfileViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 5. Emergency Contacts Screen
      composable(Screen.EmergencyContacts.route) {
        EmergencyContactsScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<ContactsViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 6. Safe Journey Live Tracking
      composable(Screen.SafeJourney.route) {
        SafeJourneyScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<JourneyViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // 7. Active SOS Emergency Mode
      composable(Screen.Emergency.route) {
        EmergencyScreen(
          viewModel = emergencyViewModel,
          onResolveEmergency = { navController.popBackStack() },
          onManageContacts = { navController.navigate(Screen.EmergencyContacts.route) },
          onOpenMedicalMode = { navController.navigate(Screen.MedicalEmergencyMode.route) },
          onOpenVoiceReport = { navController.navigate(Screen.VoiceToReport.route) },
          onOpenDisasterAlerts = { navController.navigate(Screen.DisasterAlerts.route) },
          onOpenOfflineMode = { navController.navigate(Screen.OfflineEmergency.route) },
          onOpenPostIncident = { navController.navigate(Screen.PostIncident.route) }
        )
      }

      // 8. Incident History & Logs
      composable(Screen.History.route) {
        HistoryScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<HistoryViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 9. Settings Screen
      composable(Screen.Settings.route) {
        SettingsScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<SettingsViewModel>(),
          onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
          onNavigateToLockScreenSos = { navController.navigate(Screen.LockScreenSos.route) },
          onNavigateToMesh = { navController.navigate(Screen.MeshNetwork.route) },
          onLogout = {
            authViewModel.logout {
              com.example.core.community.CommunityManager.clearSession()
              navController.navigate(Screen.Welcome.route) {
                popUpTo(0) { inclusive = true }
              }
            }
          }
        )
      }


      // 12. Fake Escape Call
      composable(Screen.FakeCall.route) {
        FakeCallScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<FakeCallViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 13. Safety Guide & Rights
      composable(Screen.SafetyGuide.route) {
        SafetyGuideScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<SafetyGuideViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 14. AI Threat Guard
      composable(Screen.ThreatGuard.route) {
        ThreatGuardScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<ThreatGuardViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // 15. Community Safety Zones
      composable(Screen.CommunitySafety.route) {
        CommunitySafetyScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<CommunityViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 16. Hardware Trigger Setup
      composable(Screen.HardwareTrigger.route) {
        HardwareTriggerScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<HardwareTriggerViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            // A simulated trigger opens the review screen and never sends a live alert.
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // 17. Offline Mesh Network
      composable(Screen.MeshNetwork.route) {
        MeshNetworkScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<MeshNetworkViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }


      // 19. Stealth Calculator Mode
      composable(Screen.StealthMode.route) {
        StealthModeScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<StealthModeViewModel>(),
          onTriggerSilentSos = {
            navController.navigate(Screen.Emergency.route)
          },
          onExitStealthToHome = {
            val target = if (com.example.data.repository.AppSessionManager.currentUser.value == null) {
              Screen.Welcome.route
            } else {
              Screen.Home.route
            }
            navController.navigate(target) {
              popUpTo(Screen.StealthMode.route) { inclusive = true }
              launchSingleTop = true
            }
          }
        )
      }

      // 20. Siren & Strobe Alarm
      composable(Screen.SirenStrobe.route) {
        SirenStrobeScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<SirenStrobeViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }



      // 24. CyberGuard Threat Analysis & Support
      composable(Screen.CyberCrimeSupport.route) {
        CyberCrimeSupportScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<CyberCrimeViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 27. Free Legal Aid & GD Drafter
      composable(Screen.LegalAid.route) {
        LegalAidScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<LegalAidViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 28. Safety Check-in Timer (Opt-in SMS on expiry)
      composable(Screen.SafetyTimer.route) {
        val timerViewModel = androidx.lifecycle.viewmodel.compose.viewModel<SafetyTimerViewModel>()
        SafetyTimerScreen(
          viewModel = timerViewModel,
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            if (timerViewModel.uiState.value.autoSendSmsOnExpiry) {
              emergencyViewModel.triggerSos(
                triggerType = com.example.domain.model.TriggerType.SAFETY_CHECK_TIMEOUT,
                note = "Safety check-in timer expired."
              )
            }
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // 31. Lock Screen & Offline SOS Guard
      composable(Screen.LockScreenSos.route) {
        LockScreenSosScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<LockScreenSosViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            // A simulated trigger opens the review screen and never sends a live alert.
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // 32. Unified Safety Map, Safe Places & Offline Maps Hub
      composable(Screen.DangerMap.route) {
        DangerMapScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<DangerMapViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = {
            navController.navigate(Screen.Emergency.route)
          }
        )
      }

      // New hackathon safety feature screens
      composable(Screen.MedicalEmergencyMode.route) {
        MedicalEmergencyModeScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<MedicalEmergencyModeViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) },
          onEditProfile = { navController.navigate(Screen.Profile.route) },
          onManageContacts = { navController.navigate(Screen.EmergencyContacts.route) }
        )
      }

      composable(Screen.CrashDetection.route) {
        CrashDetectionScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<CrashDetectionViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onTriggerSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.DisasterAlerts.route) {
        DisasterAlertsScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<DisasterAlertsViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.BreakdownAssistance.route) {
        BreakdownAssistanceScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<BreakdownAssistanceViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.MissingPerson.route) {
        MissingPersonScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<MissingPersonViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.VoiceToReport.route) {
        VoiceToReportScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<VoiceToReportViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.MultimodalHazard.route) {
        MultimodalHazardScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<MultimodalHazardViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenHazardMap = { navController.navigate(Screen.DangerMap.route) }
        )
      }

      composable(Screen.VerifiedAssistant.route) {
        VerifiedAssistantScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<VerifiedAssistantViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      composable(Screen.IncidentClassifier.route) {
        IncidentClassifierScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<IncidentClassifierViewModel>(),
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) }
        )
      }

      composable(Screen.EvidenceAnalyzer.route) {
        EvidenceAnalyzerScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<EvidenceAnalyzerViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }

      composable(Screen.OfflineEmergency.route) {
        OfflineEmergencyModeScreen(
          onNavigateBack = { navController.popBackStack() },
          onOpenSos = { navController.navigate(Screen.Emergency.route) },
          onOpenOfflineMaps = { navController.navigate(Screen.DangerMap.route) },
          onOpenContacts = { navController.navigate(Screen.EmergencyContacts.route) },
          onOpenMeshPreview = { navController.navigate(Screen.MeshNetwork.route) }
        )
      }

      composable(Screen.PostIncident.route) {
        PostIncidentSupportScreen(
          onNavigateBack = { navController.popBackStack() }
        )
      }

      // 34. Low-Battery Auto-Ping
      composable(Screen.BatteryPing.route) {
        BatteryPingScreen(
          viewModel = androidx.lifecycle.viewmodel.compose.viewModel<BatteryPingViewModel>(),
          onNavigateBack = { navController.popBackStack() }
        )
      }
      // 33. Tools Hub Screen
      composable(Screen.ToolsHub.route) {
        ToolsHubScreen(
          onNavigate = { destination -> navController.navigate(destination.route) },
          onTriggerSos = { navController.navigate(Screen.Emergency.route) }
        )
      }
    }

    // Top Floating Confirmation Prompt for Offline SMS Delivery
    GlobalSmsConfirmationBanner(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = innerPadding.calculateTopPadding() + 4.dp),
      isBangla = isBangla
    )
  }
  }
}

private data class PrimaryDestination(
  val screen: Screen,
  val icon: ImageVector,
  val label: String,
  val banglaLabel: String
)

private val primaryDestinations = listOf(
  PrimaryDestination(Screen.Home, Icons.Default.Home, "Home", "হোম"),
  PrimaryDestination(Screen.ToolsHub, Icons.Default.GridView, "Tools", "টুল"),
  PrimaryDestination(Screen.Settings, Icons.Default.Settings, "Settings", "সেটিংস")
)
