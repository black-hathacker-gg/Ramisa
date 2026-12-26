package com.example.features.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CarRepair
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.design.Core
import com.example.ui.design.HoldToSend
import com.example.ui.design.LinkState
import com.example.ui.design.Orbiter
import com.example.ui.design.PlanetSystem
import com.example.ui.design.SosSun
import com.example.ui.theme.ColorChoice
import com.example.ui.theme.LocalMood
import com.example.ui.theme.Mood
import com.example.ui.theme.UseMood
import com.example.ui.theme.rememberSkyHold
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.sensor.ShakeDetectorManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.location.EmergencyLocationManager
import com.example.core.utils.BangladeshHotlines
import com.example.data.repository.AppSessionManager
import com.example.ui.components.RamisaGuideSheet
import com.example.ui.design.QuickExitButton
import com.example.ui.design.digits
import com.example.ui.theme.Ramisa

/**
 * Something a person would actually say. Home lists situations, not features, so nobody has to
 * know which tool solves their problem. Each has its own [mood], which the app takes on as it is
 * swiped into view. A situation with a null action is not shown: to add one of
 * the upcoming features, pass its navigation callback to [HomeScreen] and the sentence appears.
 */
data class Situation(val en: String, val bn: String, val tag: String, val mood: Mood, val icon: ImageVector, val onClick: (() -> Unit)?)

/** What an SOS sent right now would really do. */
data class Reach(
  val people: List<String>?,
  val unavailable: Boolean = false,
  val canSend: Boolean = true,
  val hasLocation: Boolean = true
)

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onNavigateToSafeJourney: () -> Unit,
  onNavigateToContacts: () -> Unit,
  onNavigateToHistory: () -> Unit = {},
  onTriggerSos: () -> Unit,
  onSendSos: () -> Unit = onTriggerSos,
  onNavigateToSettings: () -> Unit = {},
  onNavigateToProfile: () -> Unit = {},
  onNavigateToFakeCall: () -> Unit = {},
  onNavigateToCommunitySafety: () -> Unit = {},
  onNavigateToHardwareTrigger: () -> Unit = {},
  onNavigateToSafetyTimer: () -> Unit = {},
  onNavigateToSafePlaces: () -> Unit = {},
  onNavigateToDangerMap: () -> Unit = {},
  onNavigateToGuides: () -> Unit = {},
  onNavigateToThreatGuard: () -> Unit = {},
  onNavigateToCyberGuard: () -> Unit = {},
  onNavigateToTools: () -> Unit = {},
  onQuickExit: () -> Unit = {},
  onNavigateToBreakdown: (() -> Unit)? = null,
  onNavigateToMissingPerson: (() -> Unit)? = null,
  onNavigateToPostIncident: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val preferences = remember(context) {
    context.applicationContext.getSharedPreferences("ramisa_guide", android.content.Context.MODE_PRIVATE)
  }
  var showGuide by rememberSaveable { mutableStateOf(false) }
  fun smsAllowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
  var canSend by remember { mutableStateOf(smsAllowed()) }
  var locationAllowed by remember { mutableStateOf(EmergencyLocationManager.hasLocationPermission(context)) }
  // Permissions can change in system settings while the app is in the background.
  LifecycleResumeEffect(Unit) {
    canSend = smsAllowed()
    locationAllowed = EmergencyLocationManager.hasLocationPermission(context)
    onPauseOrDispose { }
  }
  val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canSend = it }
  // Shake SOS is on by default, and its "Are you OK?" question needs notifications. Ask once.
  val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ShakeDetectorManager.isEnabled(context) &&
      !preferences.getBoolean("asked_notifications", false) &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      preferences.edit().putBoolean("asked_notifications", true).apply()
      notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
  val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
    locationAllowed = grants.values.any { it }
    if (locationAllowed) viewModel.refreshLocation(context)
  }

  HomeLayout(
    isBangla = isBangla,
    reach = Reach(state.contactNames.takeIf { state.activeContactCount != null }, state.contactsUnavailable, canSend, locationAllowed && state.isGpsHardwareEnabled),
    activeJourney = state.activeJourneyLabel,
    situations = listOf(
      Situation("I’m heading out", "আমি বের হচ্ছি", "btn_safe_journey", Mood.Way, Icons.Outlined.Route, onNavigateToSafeJourney),
      Situation("Check on me in a while", "একটু পরে আমার খোঁজ নিন", "btn_safety_timer", Mood.Beguni, Icons.Outlined.Timer, onNavigateToSafetyTimer),
      Situation("I need an excuse to leave", "চলে যাওয়ার অজুহাত দরকার", "btn_fake_call", Mood.Shiuli, Icons.Outlined.Call, onNavigateToFakeCall),
      Situation("A message is scaring me", "একটি মেসেজে ভয় পাচ্ছি", "card_cyber_home", Mood.Need, Icons.Outlined.Sms, onNavigateToCyberGuard),
      Situation("I need a safe place nearby", "কাছে নিরাপদ জায়গা দরকার", "card_danger_map", Mood.Akash, Icons.Outlined.Place, onNavigateToDangerMap),
      Situation("Someone is hurt", "কেউ আহত হয়েছে", "card_guides_home", Mood.Rani, Icons.Outlined.Healing, onNavigateToGuides),
      Situation("My vehicle broke down", "আমার গাড়ি নষ্ট হয়েছে", "btn_breakdown", Mood.Flood, Icons.Outlined.CarRepair, onNavigateToBreakdown),
      Situation("Someone is missing", "একজনকে পাওয়া যাচ্ছে না", "btn_missing_person", Mood.Ask, Icons.Outlined.PersonSearch, onNavigateToMissingPerson),
      Situation("It’s over. What now?", "বিপদ কেটেছে। এখন কী করব?", "btn_post_incident", Mood.Safe, Icons.Outlined.Spa, onNavigateToPostIncident)
    ),
    onAddPeople = onNavigateToContacts,
    onAllowSms = { smsPermission.launch(Manifest.permission.SEND_SMS) },
    onAllowLocation = {
      if (locationAllowed) viewModel.refreshLocation(context)
      else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    },
    onOpenJourney = onNavigateToSafeJourney,
    onDial = { number -> if (!BangladeshHotlines.openDialer(context, number)) Toast.makeText(context, number, Toast.LENGTH_LONG).show() },
    onAllTools = onNavigateToTools,
    onGuide = { showGuide = true },
    onQuickExit = onQuickExit,
    onSettings = onNavigateToSettings,
    onSosTap = onTriggerSos,
    onSosHold = onSendSos,
    onLanguage = AppSessionManager::toggleLanguage,
    modifier = modifier
  )

  if (showGuide) {
    RamisaGuideSheet(
      isBangla = isBangla,
      onDismiss = { showGuide = false },
      onComplete = {
        preferences.edit().putInt("completed_version", 1).apply()
        showGuide = false
      }
    )
  }
}

/** One object, one sentence, one row of cards. Everything else is a swipe or a tab away. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeLayout(
  isBangla: Boolean,
  reach: Reach,
  situations: List<Situation>,
  modifier: Modifier = Modifier,
  activeJourney: String? = null,
  onAddPeople: () -> Unit = {},
  onAllowSms: () -> Unit = {},
  onAllowLocation: () -> Unit = {},
  onOpenJourney: () -> Unit = {},
  onDial: (String) -> Unit = {},
  onAllTools: () -> Unit = {},
  onGuide: () -> Unit = {},
  onQuickExit: () -> Unit = {},
  onSettings: () -> Unit = {},
  onSosTap: () -> Unit = {},
  onSosHold: () -> Unit = {},
  onLanguage: () -> Unit = {},
  previewHold: Float = 0f
) {
  val own by ColorChoice.current.collectAsStateWithLifecycle()
  val open = situations.filter { it.onClick != null }
  val pager = rememberPagerState { open.size }
  // The app keeps the person's own colour until they start swiping.
  var swiped by remember { mutableStateOf(false) }
  LaunchedEffect(pager) { pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) swiped = true } }
  val ready = reach.people == null || (reach.people.isNotEmpty() && reach.canSend)
  UseMood(if (swiped) open[pager.currentPage].mood else if (ready) own.mood else Mood.Need)
  val skyHold = rememberSkyHold()
  var hold by remember { mutableFloatStateOf(previewHold) }

  Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
    TopRow(isBangla, onDial, onGuide, onQuickExit, onLanguage, onSettings)
    val (headline, fix) = reachWords(isBangla, reach, onAddPeople, onAllowSms, onAllowLocation)
    PlanetSystem(
      people = reach.people.orEmpty().mapIndexed { i, name -> Orbiter("$i:$name", name, i, if (reach.canSend) LinkState.Sent else LinkState.Off) },
      description = headline, core = Core.Sos, hold = hold,
      onTapPlanet = { onAddPeople() }, onAdd = onAddPeople,
      openLabel = if (isBangla) "আপনার মানুষ খুলুন" else "Open your people",
      modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().height(350.dp).testTag("card_contacts")
    ) {
      HoldToSend(
        onComplete = onSosHold, onTap = onSosTap,
        tapLabel = if (isBangla) "SOS পাতা খুলুন" else "Open SOS", holdLabel = if (isBangla) "SOS পাঠাতে চেপে ধরুন" else "Hold to send SOS",
        onProgress = { if (previewHold == 0f) { hold = it; skyHold(it) } }, modifier = Modifier.testTag("sos_button")
      ) { progress ->
        SosSun(progress, 128.dp, ring = false) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SOS", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold))
            Text(if (isBangla) "চেপে ধরুন" else "hold me", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
          }
        }
      }
    }
    Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(headline, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
      if (fix != null) Button(
        onClick = fix.second, shape = CircleShape,
        modifier = Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 58.dp).testTag("btn_fix_reach")
      ) { Text(fix.first, style = MaterialTheme.typography.titleLarge) }
      else if (!reach.people.isNullOrEmpty()) Text(
        if (isBangla) "SOS চেপে ধরলে তাঁরা SMS-এ আপনার অবস্থান পাবেন।" else "Hold SOS and they get your location by SMS.",
        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
      )
      activeJourney?.let { ActiveJourney(it, isBangla, onOpenJourney) }
    }
    HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 60.dp), pageSpacing = 14.dp, modifier = Modifier.padding(top = 24.dp).widthIn(max = 560.dp)) { page -> SituationCard(open[page], isBangla) }
    Dots(open.size, pager.currentPage)
    TextButton(onClick = onAllTools, modifier = Modifier.heightIn(min = 52.dp).padding(bottom = 8.dp).testTag("btn_all_tools")) {
      Text(if (isBangla) "সব টুল দেখুন" else "See every tool", style = MaterialTheme.typography.labelLarge)
    }
  }
}

@Composable
private fun TopRow(isBangla: Boolean, onDial: (String) -> Unit, onGuide: () -> Unit, onQuickExit: () -> Unit, onLanguage: () -> Unit, onSettings: () -> Unit) {
  var calling by rememberSaveable { mutableStateOf(false) }
  Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Pill(if (isBangla) "৯৯৯ কল" else "Call 999", Modifier.testTag("hotline_info_bar")) { calling = true }
    Spacer(Modifier.weight(1f))
    TextButton(onClick = onLanguage, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onBackground), modifier = Modifier.testTag("btn_language_toggle")) { Text(if (isBangla) "English" else "বাংলা") }
    IconButton(onClick = onGuide, modifier = Modifier.testTag("btn_help_guide")) { Icon(Icons.Outlined.HelpOutline, if (isBangla) "ব্যবহারের গাইড" else "How Ramisa works") }
    QuickExitButton(onQuickExit, label = if (isBangla) "অ্যাপ লুকান" else "Hide the app")
    IconButton(onClick = onSettings, modifier = Modifier.testTag("btn_settings")) { Icon(Icons.Outlined.Settings, if (isBangla) "সেটিংস" else "Settings") }
  }
  if (calling) CallSheet(isBangla, onDial) { calling = false }
}

@Composable
private fun Pill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  Surface(onClick = onClick, shape = CircleShape, color = LocalMood.current.card, contentColor = MaterialTheme.colorScheme.onBackground, modifier = modifier.heightIn(min = 48.dp)) {
    Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Text(text, style = MaterialTheme.typography.labelLarge) }
  }
}

/** What an SOS sent right now would really do, in one sentence, and the one thing that would fix it. */
private fun reachWords(isBangla: Boolean, reach: Reach, onAddPeople: () -> Unit, onAllowSms: () -> Unit, onAllowLocation: () -> Unit): Pair<String, Pair<String, () -> Unit>?> {
  val count = reach.people?.size ?: 0
  val n = count.digits(isBangla)
  val headline = when {
    reach.unavailable -> if (isBangla) "আপনার পরিচিতি খোলা যায়নি।" else "Your contacts couldn’t be opened."
    reach.people == null -> if (isBangla) "দেখছি কে আপনার খবর পাবেন…" else "Checking who you can reach…"
    count == 0 -> if (isBangla) "এখনও কেউ আপনার সাথে নেই" else "Nobody’s with you yet"
    !reach.canSend -> if (isBangla) "আপনার SOS এখনও পাঠানো যাবে না" else "Your SOS can’t be sent yet"
    !reach.hasLocation -> if (isBangla) "$n জন SOS পাবেন, তবে অবস্থান ছাড়া" else if (count == 1) "1 person gets your SOS, but not where you are" else "$n people get your SOS, but not where you are"
    else -> if (isBangla) "$n জন আপনার সাথে আছেন" else if (count == 1) "1 person is with you" else "$n people are with you"
  }
  val fix: Pair<String, () -> Unit>? = when {
    reach.unavailable -> (if (isBangla) "পরিচিতি খুলুন" else "Open people") to onAddPeople
    reach.people == null -> null
    count == 0 -> (if (isBangla) "প্রথম জনকে যোগ করুন" else "Add your first person") to onAddPeople
    !reach.canSend -> (if (isBangla) "SMS-এর অনুমতি দিন" else "Allow SMS") to onAllowSms
    !reach.hasLocation -> (if (isBangla) "অবস্থান চালু করুন" else "Turn on location") to onAllowLocation
    else -> null
  }
  return headline to fix
}

@Composable
private fun SituationCard(s: Situation, isBangla: Boolean) {
  Box(
    Modifier.fillMaxWidth().heightIn(min = 148.dp).clip(MaterialTheme.shapes.extraLarge).background(Brush.linearGradient(listOf(s.mood.top, s.mood.mid)))
      .clickable(role = Role.Button) { s.onClick?.invoke() }.testTag(s.tag)
  ) {
    Box(Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-14).dp).size(112.dp).background(Color.White.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
      Icon(s.icon, null, tint = s.mood.accent, modifier = Modifier.size(52.dp))
    }
    Text(if (isBangla) s.bn else s.en, style = MaterialTheme.typography.headlineSmall, color = s.mood.ink, modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 60.dp, bottom = 18.dp, top = 76.dp))
  }
}

@Composable
private fun Dots(count: Int, current: Int) {
  val ink = MaterialTheme.colorScheme.onBackground
  Row(Modifier.padding(top = 14.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    repeat(count) { i -> Box(Modifier.height(8.dp).width(if (i == current) 22.dp else 8.dp).background(ink.copy(alpha = if (i == current) 1f else 0.3f), CircleShape)) }
  }
}

@Composable
private fun ActiveJourney(label: String, isBangla: Boolean, onOpen: () -> Unit) {
  Column(
    Modifier.padding(top = 18.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalMood.current.card)
      .clickable(role = Role.Button, onClick = onOpen).testTag("banner_active_journey_home").padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(if (isBangla) "আপনি পথে আছেন" else "You’re on the way", style = MaterialTheme.typography.titleLarge)
    Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(if (isBangla) "পৌঁছে গেলে জানান" else "Tell your people when you arrive", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
  }
}

/** National numbers, set as large as they are important. They open the dialer and never auto-call. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallSheet(isBangla: Boolean, onDial: (String) -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(if (isBangla) "এখনই ফোন" else "Call now", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
      listOf(
        Triple(BangladeshHotlines.EMERGENCY, "Police, fire, ambulance", "পুলিশ, ফায়ার সার্ভিস, অ্যাম্বুলেন্স"),
        Triple(BangladeshHotlines.VIOLENCE_SUPPORT, "Violence against women and children", "নারী ও শিশু নির্যাতন প্রতিরোধ"),
        Triple(BangladeshHotlines.CHILD_HELP, "Child helpline", "শিশু সহায়তা")
      ).forEach { (number, en, bn) ->
        Row(
          Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button) { onDial(number) }
            .testTag("hotline_$number").heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Text(number.digits(isBangla), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 88.dp))
          Text(if (isBangla) bn else en, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
      }
    }
  }
}
