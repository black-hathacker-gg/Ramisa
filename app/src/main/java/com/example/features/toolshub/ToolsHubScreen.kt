package com.example.features.toolshub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.navigation.Screen
import com.example.data.repository.AppSessionManager
import com.example.ui.components.SafetyActionRow
import com.example.ui.components.SafetyToolDetailsSheet
import kotlinx.coroutines.launch

private data class ToolText(val english: String, val bangla: String) {
  fun text(isBangla: Boolean): String = if (isBangla) bangla else english
}

private enum class ToolGroup(val label: ToolText) {
  EVERYDAY(ToolText("Journeys & checks", "যাত্রা ও চেক-ইন")),
  PROTECTION(ToolText("Protection", "সুরক্ষা")),
  SUPPORT(ToolText("Maps, guides & support", "মানচিত্র, গাইড ও সহায়তা")),
  SAFETY_AI(ToolText("Emergency & AI helpers", "জরুরি ও এআই সহায়ক"))
}

private data class SafetyTool(
  val route: Screen,
  val title: ToolText,
  val subtitle: ToolText,
  val icon: ImageVector,
  val testTag: String
) {
  fun matches(query: String): Boolean {
    val labels = "${title.english} ${title.bangla} ${subtitle.english} ${subtitle.bangla}"
    return query.split(' ').all { word -> labels.contains(word, ignoreCase = true) }
  }
}

private val toolsByGroup = mapOf(
  ToolGroup.EVERYDAY to listOf(
    SafetyTool(Screen.SafeJourney, ToolText("Journey & ride monitor", "যাত্রা ও রাইড মনিটর"),
      ToolText("Log vehicle details, share coordinates and check in on arrival", "গাড়ির তথ্য, অবস্থান শেয়ার ও পৌঁছে চেক-ইন"),
      Icons.AutoMirrored.Filled.DirectionsWalk, "tool_safe_journey"),
    SafetyTool(Screen.SafetyTimer, ToolText("Safety check-in timer", "চেক-ইন টাইমার"),
      ToolText("Set a check-in deadline with optional SMS alert", "চেক-ইনের সময়সীমা ঠিক করুন"),
      Icons.Default.Timer, "tool_safety_timer"),
    SafetyTool(Screen.EmergencyContacts, ToolText("Emergency contacts", "জরুরি পরিচিতি"),
      ToolText("Manage trusted contacts and SMS recipients", "বিশ্বস্ত পরিচিতি ও SMS প্রাপক ঠিক করুন"),
      Icons.Default.Contacts, "tool_contacts"),
    SafetyTool(Screen.FakeCall, ToolText("Fake call", "ফেক কল"),
      ToolText("Schedule a simulated incoming call", "নকল ইনকামিং কলের সময় ঠিক করুন"),
      Icons.Default.PhoneCallback, "tool_fake_call")
  ),
  ToolGroup.PROTECTION to listOf(
    SafetyTool(Screen.ThreatGuard, ToolText("Sound monitor (YAMNet)", "শব্দ পর্যবেক্ষণ"),
      ToolText("Opt-in on-device distress sound monitor", "ডিভাইসেই বিপদের শব্দ শনাক্ত করুন"),
      Icons.Default.Sensors, "tool_threat_guard"),
    SafetyTool(Screen.SirenStrobe, ToolText("Siren & strobe", "সাইরেন ও আলো"),
      ToolText("Play an alarm and flash the device light", "অ্যালার্ম বাজান ও ফ্ল্যাশ চালান"),
      Icons.AutoMirrored.Filled.VolumeUp, "tool_siren_strobe"),
    SafetyTool(Screen.HardwareTrigger, ToolText("Hardware SOS", "হার্ডওয়্যার SOS"),
      ToolText("Configure shake and volume shortcuts", "ফোন ঝাঁকানো ও বাটনের শর্টকাট দেখুন"),
      Icons.Default.FlashOn, "tool_hardware_trigger"),
    SafetyTool(Screen.LockScreenSos, ToolText("Lock screen SOS", "লকস্ক্রিন SOS"),
      ToolText("Set up an SOS shortcut from the lock screen", "লকস্ক্রিন থেকে SOS শর্টকাট সেট করুন"),
      Icons.Default.Lock, "tool_lockscreen_sos"),
    SafetyTool(Screen.BatteryPing, ToolText("Low-battery ping", "কম ব্যাটারি সতর্কতা"),
      ToolText("Opt-in low-battery location alert", "কম ব্যাটারিতে অবস্থানের সতর্কতা পরিচালনা করুন"),
      Icons.Default.BatteryAlert, "tool_battery_ping"),
    SafetyTool(Screen.StealthMode, ToolText("Stealth calculator", "গোপন ক্যালকুলেটর"),
      ToolText("Discreet keypad and PIN unlock", "গোপন কীপ্যাড ও SOS শর্টকাট খুলুন"),
      Icons.Default.Lock, "tool_stealth_mode"),
    SafetyTool(Screen.MeshNetwork, ToolText("Offline mesh preview", "অফলাইন মেশ অনুশীলন"),
      ToolText("On-device relay workflow preview", "ডিভাইসে রিলের অনুশীলন দেখুন"),
      Icons.Default.Hub, "tool_mesh_network")
  ),
  ToolGroup.SUPPORT to listOf(
    SafetyTool(Screen.DangerMap, ToolText("Safety map & safe places", "মানচিত্র ও নিরাপদ স্থান"),
      ToolText("Time-limited hazard reports, police/hospital directory & offline maps", "সময়সীমাবদ্ধ রিপোর্ট, থানা/হাসপাতাল ও অফলাইন মানচিত্র"),
      Icons.Default.Map, "tool_danger_map"),
    SafetyTool(Screen.SafetyGuide, ToolText("Reviewed guides & first aid", "নির্দেশিকা ও প্রাথমিক চিকিৎসা"),
      ToolText("Reviewed safety rights, first aid, self-defense & wellness helplines", "নিরাপত্তা অধিকার, চিকিৎসা, আত্মরক্ষা ও সহায়তা"),
      Icons.AutoMirrored.Filled.Assignment, "tool_legal_guide"),
    SafetyTool(Screen.CyberCrimeSupport, ToolText("CyberGuard threat analysis", "সাইবারগার্ড বিশ্লেষণ"),
      ToolText("Analyze phishing, blackmail, impersonation & bullying", "ফিশিং, ব্ল্যাকমেইল, ফেক আইডি ও হয়রানি বিশ্লেষণ"),
      Icons.Default.Security, "tool_cyber_crime"),
    SafetyTool(Screen.LegalAid, ToolText("Legal aid & GD drafter", "আইনি সহায়তা ও জিডি"),
      ToolText("Legal support contacts and General Diary drafter", "আইনি সহায়তা ও জিডির খসড়া লিখুন"),
      Icons.Default.Gavel, "tool_legal_aid"),
    SafetyTool(Screen.CommunitySafety, ToolText("Community safety", "কমিউনিটি নিরাপত্তা"),
      ToolText("Forum, time-limited area observations & safe-walk", "ফোরাম ও সময়সীমাবদ্ধ এলাকার পর্যবেক্ষণ"),
      Icons.Default.Group, "tool_community_safety"),
    SafetyTool(Screen.History, ToolText("Incident history", "ঘটনার ইতিহাস"),
      ToolText("Review saved incident summaries and SMS receipts", "সংরক্ষিত ঘটনা ও SMS-এর অবস্থা দেখুন"),
      Icons.Default.History, "tool_history")
  ),
  ToolGroup.SAFETY_AI to listOf(
    SafetyTool(Screen.MedicalEmergencyMode,
      ToolText("Medical emergency card", "চিকিৎসা জরুরি কার্ড"),
      ToolText("Show blood group, allergies, medicines & responder card", "রক্তের গ্রুপ, অ্যালার্জি, ওষুধ ও রেসপন্ডার কার্ড দেখান"),
      Icons.Default.LocalHospital, "tool_medical_emergency"),
    SafetyTool(Screen.CrashDetection,
      ToolText("AI crash detection", "এআই দুর্ঘটনা শনাক্তকরণ"),
      ToolText("Local motion candidate prompt with explicit confirm only", "স্থানীয় গতি শনাক্তকরণ, স্পষ্ট নিশ্চিতকরণ ছাড়া কিছুই যায় না"),
      Icons.Default.DirectionsCar, "tool_crash_detection"),
    SafetyTool(Screen.DisasterAlerts,
      ToolText("Fire & disaster alerts", "আগুন ও দুর্যোগ সতর্কতা"),
      ToolText("Offline advisories, checklists & hotlines", "অফলাইন পরামর্শ, চেকলিস্ট ও হটলাইন"),
      Icons.Default.Warning, "tool_disaster_alerts"),
    SafetyTool(Screen.BreakdownAssistance,
      ToolText("Vehicle breakdown help", "যানবাহন বিকল সহায়তা"),
      ToolText("Roadside checklist & assistance hotlines", "রাস্তার পাশে চেকলিস্ট ও সহায়তা হটলাইন"),
      Icons.Default.Build, "tool_breakdown_assistance"),
    SafetyTool(Screen.MissingPerson,
      ToolText("Missing person alert", "নিখোঁজ ব্যক্তির এলার্ট"),
      ToolText("Rapid shareable alert, GD draft & helplines", "দ্রুত শেয়ারযোগ্য এলার্ট, জিডি খসড়া ও হেল্পলাইন"),
      Icons.Default.Person, "tool_missing_person"),
    SafetyTool(Screen.VoiceToReport,
      ToolText("Voice-to-incident report", "ভয়েস থেকে ঘটনার রিপোর্ট"),
      ToolText("Spoken Bangla, Banglish or English to structured draft", "বাংলা, বাংলিশ বা ইংরেজি কথা থেকে গোছানো খসড়া"),
      Icons.Default.Mic, "tool_voice_to_report"),
    SafetyTool(Screen.MultimodalHazard,
      ToolText("Photo & text hazard check", "ছবি ও লেখা ঝুঁকি যাচাই"),
      ToolText("Offline image cues to suggested hazard draft", "অফলাইন ছবির সূত্র থেকে ঝুঁকির খসড়া"),
      Icons.Default.Search, "tool_multimodal_hazard"),
    SafetyTool(Screen.VerifiedAssistant,
      ToolText("Verified emergency assistant", "যাচাইকৃত জরুরি সহায়ক"),
      ToolText("Source-attributed first aid, rights & support answers", "সূত্রসহ প্রাথমিক চিকিৎসা, অধিকার ও সহায়তার উত্তর"),
      Icons.Default.Info, "tool_verified_assistant"),
    SafetyTool(Screen.IncidentClassifier,
      ToolText("Incident domain classifier", "ঘটনার বিভাগ নির্ধারণ"),
      ToolText("Transparent five-domain triage & summary", "স্বচ্ছ পাঁচ বিভাগের শ্রেণিবিভাগ ও সারসংক্ষেপ"),
      Icons.Default.Security, "tool_incident_classifier"),
    SafetyTool(Screen.EvidenceAnalyzer,
      ToolText("Evidence organizer", "প্রমাণ সংগঠক"),
      ToolText("Categorize audio, image notes & build shareable bundle", "অডিও, ছবি ও নোট সাজিয়ে শেয়ারযোগ্য বান্ডেল"),
      Icons.AutoMirrored.Filled.Assignment, "tool_evidence_analyzer"),
    SafetyTool(Screen.OfflineEmergency,
      ToolText("Offline emergency toolkit", "অফলাইন জরুরি টুলকিট"),
      ToolText("Device-only first aid, medical card & dialer", "ডিভাইসেই প্রাথমিক চিকিৎসা, মেডিকেল কার্ড ও ডায়ালার"),
      Icons.Default.Hub, "tool_offline_emergency"),
    SafetyTool(Screen.PostIncident,
      ToolText("After-incident support", "ঘটনার পরের সহায়তা"),
      ToolText("Medical, legal, counseling & shelter resources", "চিকিৎসা, আইনি, কাউন্সেলিং ও আশ্রয়ের সহায়তা"),
      Icons.Default.Group, "tool_post_incident")
  )
)

@Composable
fun ToolsHubScreen(onNavigate: (Screen) -> Unit, onTriggerSos: () -> Unit) {
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
  var query by rememberSaveable { mutableStateOf("") }
  var selectedGroup by rememberSaveable { mutableStateOf<ToolGroup?>(null) }
  var detailsRoute by rememberSaveable { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val dismissKeyboard = {
    focusManager.clearFocus()
    keyboardController?.hide()
  }
  val scrollScope = rememberCoroutineScope()
  val matchingGroups = toolsByGroup
    .filterKeys { selectedGroup == null || selectedGroup == it }
    .mapValues { (_, tools) -> tools.filter { it.matches(query.trim()) } }
    .filterValues { it.isNotEmpty() }

  fun resetListPosition() {
    scrollScope.launch { listState.scrollToItem(0) }
  }

  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Box(contentAlignment = Alignment.TopCenter) {
      Column(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding()
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (isBangla) "নিরাপত্তা টুল" else "Safety tools",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() }
          )
          FilledTonalButton(onClick = onTriggerSos, modifier = Modifier.testTag("tools_sos")) {
            Text("SOS", fontWeight = FontWeight.SemiBold)
          }
        }
        OutlinedTextField(
          value = query,
          onValueChange = {
            query = it
            selectedGroup = null
            resetListPosition()
          },
          label = { Text(if (isBangla) "টুল খুঁজুন" else "Search tools") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = {
                query = ""
                resetListPosition()
              }) {
                Icon(Icons.Default.Close, contentDescription = if (isBangla) "লেখা মুছুন" else "Clear search")
              }
            }
          },
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("search_tools"),
          shape = RoundedCornerShape(14.dp),
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { dismissKeyboard() })
        )
        LazyRow(
          contentPadding = PaddingValues(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(listOf(null) + ToolGroup.entries, key = { it?.name ?: "ALL" }) { group ->
            FilterChip(
              selected = selectedGroup == group,
              onClick = {
                selectedGroup = group
                focusManager.clearFocus()
                resetListPosition()
              },
              label = { Text(group?.label?.text(isBangla) ?: if (isBangla) "সব" else "All") },
              modifier = Modifier.heightIn(min = 48.dp)
            )
          }
        }
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxWidth().weight(1f),
          contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          if (matchingGroups.isEmpty()) {
            item {
              Text(
                text = if (isBangla) "কোনো টুল পাওয়া যায়নি" else "No matching tools",
                modifier = Modifier.padding(vertical = 20.dp),
                style = MaterialTheme.typography.bodyLarge
              )
            }
          }
          matchingGroups.forEach { (group, tools) ->
            item(key = group.name) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = group.label.text(isBangla),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold
                )
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(16.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                  Column {
                    tools.forEachIndexed { index, tool ->
                      if (index > 0) HorizontalDivider()
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        SafetyActionRow(
                          title = tool.title.text(isBangla),
                          icon = tool.icon,
                          onClick = {
                            dismissKeyboard()
                            onNavigate(tool.route)
                          },
                          modifier = Modifier.weight(1f).heightIn(min = 72.dp).testTag(tool.testTag)
                        )
                        IconButton(
                          onClick = { detailsRoute = tool.route.route },
                          modifier = Modifier.padding(end = 4.dp).testTag("details_${tool.route.route}")
                        ) {
                          Icon(
                            Icons.Default.Info,
                            contentDescription = if (isBangla) "${tool.title.bangla}: বিস্তারিত"
                              else "${tool.title.english} details"
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
  val selectedTool = toolsByGroup.values.asSequence().flatten().firstOrNull {
    it.route.route == detailsRoute
  }
  if (selectedTool != null) {
    SafetyToolDetailsSheet(
      route = selectedTool.route,
      title = selectedTool.title.text(isBangla),
      description = selectedTool.subtitle.text(isBangla),
      icon = selectedTool.icon,
      isBangla = isBangla,
      onDismiss = { detailsRoute = null },
      onOpen = {
        detailsRoute = null
        onNavigate(selectedTool.route)
      }
    )
  }
}
