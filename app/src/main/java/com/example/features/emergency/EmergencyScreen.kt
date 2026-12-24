package com.example.features.emergency

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.design.Core
import com.example.ui.design.LinkState
import com.example.ui.design.Orbiter
import com.example.ui.design.PlanetIcon
import com.example.ui.design.PlanetSystem
import com.example.ui.design.SoftDivider
import com.example.ui.design.SosBar
import com.example.ui.design.SosSun
import com.example.ui.theme.LocalMood
import com.example.ui.theme.Mood
import com.example.ui.theme.MoodTheme
import com.example.ui.theme.UseMood
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.RamisaSafetyEngine
import com.example.core.location.EmergencyLocationManager
import com.example.data.repository.AppSessionManager
import com.example.domain.model.EmergencyContact
import com.example.ui.design.FilterChip
import com.example.ui.design.HoldToSend
import com.example.ui.design.KeepScreenOn
import com.example.ui.design.digits
import com.example.ui.theme.Ramisa

/**
 * The SOS screen. Sending always comes first; describing what happened is optional and comes after.
 * Nothing on this screen waits for a classifier, a network call or a second confirmation.
 */
@Composable
fun EmergencyScreen(
  viewModel: EmergencyViewModel,
  onResolveEmergency: () -> Unit,
  modifier: Modifier = Modifier,
  onManageContacts: (() -> Unit)? = null,
  onOpenMedicalMode: (() -> Unit)? = null,
  onOpenVoiceReport: (() -> Unit)? = null,
  onOpenDisasterAlerts: (() -> Unit)? = null,
  onOpenOfflineMode: (() -> Unit)? = null,
  onOpenPostIncident: (() -> Unit)? = null
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsState()
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
  val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshPermissions() }
  val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.refreshLocation() }

  MoodTheme {
    KeepScreenOn(state.emergencyEventId.isNotBlank())
    EmergencyLayout(
      state = state,
      isBangla = isBangla,
      modifier = modifier,
      onSend = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.triggerSos(note = state.incidentSummary.conciseSmsSummary, autoCall = false)
        else smsPermission.launch(Manifest.permission.SEND_SMS)
      },
      onHint = {
        Toast.makeText(context, if (isBangla) "পাঠাতে চেপে ধরে রাখুন" else "Keep holding to send", Toast.LENGTH_SHORT).show()
      },
      onAllowSms = { smsPermission.launch(Manifest.permission.SEND_SMS) },
      onManageContacts = onManageContacts,
      onRefreshLocation = {
        if (EmergencyLocationManager.hasLocationPermission(context)) viewModel.refreshLocation()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
      },
      more = listOfNotNull(
        onOpenMedicalMode?.let { MoreHelp("Show my medical card", "আমার মেডিকেল কার্ড দেখান", "btn_sos_open_medical", it) },
        onOpenVoiceReport?.let { MoreHelp("Say what happened", "কী হয়েছে মুখে বলুন", "btn_sos_open_voice_report", it) },
        onOpenDisasterAlerts?.let { MoreHelp("Fire, flood or cyclone", "আগুন, বন্যা বা ঘূর্ণিঝড়", "btn_sos_open_disaster_alerts", it) },
        onOpenOfflineMode?.let { MoreHelp("Help that works offline", "ইন্টারনেট ছাড়া সহায়তা", "btn_sos_open_offline_mode", it) },
        onOpenPostIncident?.let { MoreHelp("It’s over. What now?", "বিপদ কেটেছে। এখন কী করব?", "btn_sos_open_post_incident", it) }
      ),
      onDial = { openDialer(context, it) },
      onSafe = { viewModel.showResolveDialog(true) },
      onSituation = viewModel::selectIncidentSituation,
      onNote = viewModel::updateIncidentNoteDraft,
      onCopySummary = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("RAMISA Incident Summary", state.incidentSummary.detailedSummary))
        Toast.makeText(context, if (isBangla) "কপি হয়েছে" else "Summary copied", Toast.LENGTH_SHORT).show()
      }
    )
    if (state.isResolveDialogVisible) PinSheet(
      pin = state.enteredPin, error = state.pinErrorMessage, hasPin = state.hasSafetyPin, isBangla = isBangla,
      onPin = viewModel::onPinEntered,
      onConfirm = { viewModel.resolveEmergency(onResolveEmergency) },
      onDismiss = { viewModel.showResolveDialog(false) }
    )
  }
}

/** Another tool that is useful in an emergency. Opening one never sends anything. */
data class MoreHelp(val en: String, val bn: String, val tag: String, val onClick: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencyLayout(
  state: EmergencyUiState,
  isBangla: Boolean,
  modifier: Modifier = Modifier,
  more: List<MoreHelp> = emptyList(),
  onSend: () -> Unit = {},
  onHint: () -> Unit = {},
  onAllowSms: () -> Unit = {},
  onManageContacts: (() -> Unit)? = {},
  onRefreshLocation: () -> Unit = {},
  onDial: (String) -> Unit = {},
  onSafe: () -> Unit = {},
  onSituation: (RamisaSafetyEngine.IncidentSituation) -> Unit = {},
  onNote: (String) -> Unit = {},
  onCopySummary: () -> Unit = {}
) {
  val signals = Ramisa.signals
  val recipients = state.emergencyContacts.filter { it.smsEnabled }
  val active = state.emergencyEventId.isNotBlank()
  val busy = state.isDispatching || state.isSmsFallbackQueued
  val total = state.lastReport?.totalAttempted ?: recipients.size
  val title = when {
    recipients.isEmpty() && !active -> if (isBangla) "পাঠানোর মতো কেউ নেই" else "There’s nobody to send to yet"
    !state.isSmsPermissionGranted && !active -> if (isBangla) "SMS-এর অনুমতি দরকার" else "Ramisa needs permission to send SMS"
    state.isDispatching -> if (isBangla) "পাঠানো হচ্ছে…" else "Sending now…"
    active && state.contactsNotifiedCount == 0 && busy -> if (isBangla) "নেটওয়ার্কের অপেক্ষায়…" else "Waiting for the network…"
    active && state.contactsNotifiedCount == 0 -> if (isBangla) "পাঠানো নিশ্চিত হয়নি। ফোন করুন।" else "Not confirmed as sent. Call someone."
    everyoneTold(state, recipients) -> if (isBangla) "সবাই জেনে গেছেন।" else "They all know."
    active -> if (isBangla) "${total.digits(true)} জনের মধ্যে ${state.contactsNotifiedCount.digits(true)} জনকে পাঠানো হয়েছে" else "Sent to ${state.contactsNotifiedCount} of $total"
    else -> if (isBangla) "সবাইকে জানাতে চেপে ধরুন" else "Hold to alert your people"
  }

  // Red while anyone is still waiting; dusk once a delivery receipt has come back for everyone.
  val links = recipients.associate { it.id to linkOf(state, it, active) }
  val everyoneKnows = active && links.isNotEmpty() && links.values.all { it == LinkState.Delivered }
  UseMood(if (everyoneKnows) Mood.Known else Mood.Alarm)
  var hold by remember { mutableFloatStateOf(0f) }

  Surface(modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
    Column(
      Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PlanetSystem(
          people = recipients.map { p -> Orbiter(p.id, p.name, state.emergencyContacts.indexOf(p), links.getValue(p.id), failed = hasFailed(state, p)) },
          description = title, core = if (active) Core.Eclipse else Core.Sos, hold = hold,
          onAdd = onManageContacts, openLabel = if (isBangla) "আপনার মানুষ খুলুন" else "Open your people",
          modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 440.dp).fillMaxWidth().height(if (active) 280.dp else 320.dp)
        ) {
          if (active) Text(clock(state.elapsedSeconds).digits(isBangla), style = MaterialTheme.typography.headlineSmall, color = Color.White)
          else HoldToSend(
            onComplete = onSend, onTap = onHint, enabled = !busy && recipients.isNotEmpty() && state.isSmsPermissionGranted,
            tapLabel = if (isBangla) "নির্দেশনা" else "Hint",
            holdLabel = if (isBangla) "SOS পাঠাতে চেপে ধরুন" else "Hold to send SOS",
            onProgress = { hold = it }, modifier = Modifier.testTag("btn_resend_sim_sms")
          ) { progress ->
            SosSun(progress, 128.dp, ring = false) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SOS", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold))
                Text(if (isBangla) "চেপে ধরুন" else "hold me", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
        Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("emergency_title").semantics { heading(); liveRegion = LiveRegionMode.Polite })

        if (!active) when {
          recipients.isEmpty() -> onManageContacts?.let { Primary(if (isBangla) "একজনকে যোগ করুন" else "Add someone you trust", it) }
          !state.isSmsPermissionGranted -> Primary(if (isBangla) "SMS-এর অনুমতি দিন" else "Allow SMS", onAllowSms)
        } else Primary(if (isBangla) "আমি এখন নিরাপদ" else "I’m safe now", onSafe, Modifier.testTag("btn_resolve_sos"))

        Recipients(state, recipients, active, isBangla)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
            Triple("999", if (isBangla) "জরুরি" else "Emergency", "btn_call_999"),
            Triple("109", if (isBangla) "নারী ও শিশু" else "Violence", "btn_call_109"),
            Triple("1098", if (isBangla) "শিশু" else "Children", "btn_call_1098")
          ).forEach { (number, label, tag) -> DialTile(number.digits(isBangla), label, Modifier.weight(1f).testTag(tag)) { onDial(number) } }
        }
        state.primaryContact?.let { person ->
          OutlinedButton(onClick = { onDial(person.phone) }, shape = CircleShape, border = BorderStroke(1.dp, signals.ink3), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("btn_call_primary_contact")) {
            Text(if (isBangla) "${person.name}-কে ফোন করুন" else "Call ${person.name}", style = MaterialTheme.typography.titleSmall)
          }
        }

        if (active) HoldToSend(
          onComplete = onSend, onTap = onHint, enabled = !busy && recipients.isNotEmpty(),
          tapLabel = if (isBangla) "নির্দেশনা" else "Hint",
          holdLabel = if (isBangla) "আবার পাঠাতে চেপে ধরুন" else "Hold to send again",
          modifier = Modifier.fillMaxWidth().testTag("btn_resend_sim_sms")
        ) { progress ->
          SosBar(progress, Modifier.fillMaxWidth().height(64.dp)) {
            Text(if (isBangla) "আবার পাঠাতে চেপে ধরুন" else "Hold to send again", style = MaterialTheme.typography.titleMedium, color = Color.White)
          }
        }

        // Optional, and only ever an addition to an alert that is already possible.
        Column(Modifier.fillMaxWidth().testTag("card_incident_summary_assistant"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (isBangla) "কী হচ্ছে জানাতে চাইলে" else "Add what’s happening, if you can", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RamisaSafetyEngine.IncidentSituation.entries.forEach { situation ->
              FilterChip(
                selected = state.selectedSituation == situation, onClick = { onSituation(situation) },
                label = { Text(if (isBangla) situation.labelBn else situation.labelEn, style = MaterialTheme.typography.labelLarge) },
                shape = MaterialTheme.shapes.small, modifier = Modifier.heightIn(min = 48.dp)
              )
            }
          }
          OutlinedTextField(
            value = state.incidentNoteDraft, onValueChange = onNote, singleLine = true,
            label = { Text(if (isBangla) "গাড়ির নম্বর, কাছের চিহ্ন, আঘাত" else "Number plate, landmark, injury") },
            shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("input_incident_context")
          )
          Text(
            if (isBangla) "SMS-এ যা যোগ হবে:" else "This goes in your next SMS:",
            style = MaterialTheme.typography.labelMedium, color = signals.ink2
          )
          Text(state.incidentSummary.conciseSmsSummary, style = MaterialTheme.typography.bodyMedium)
          TextButton(onClick = onCopySummary, modifier = Modifier.testTag("btn_copy_incident_summary")) { Text(if (isBangla) "পুরো সারাংশ কপি করুন" else "Copy the full summary") }
        }

        if (more.isNotEmpty()) Column(Modifier.fillMaxWidth().testTag("card_universal_sos_actions")) {
          Text(if (isBangla) "আরও সহায়তা" else "More help", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
          more.forEachIndexed { i, item ->
            Row(
              Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = item.onClick).testTag(item.tag),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(if (isBangla) item.bn else item.en, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
              Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.primary)
            }
            if (i < more.lastIndex) SoftDivider()
          }
        }

        Column(Modifier.fillMaxWidth().padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(if (isBangla) "আপনার অবস্থান" else "Your location", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
          Text(state.locationLabel, style = MaterialTheme.typography.bodyMedium)
          if (state.location.isAvailable) Text("${state.location.latitude}, ${state.location.longitude}", style = MaterialTheme.typography.bodySmall, color = signals.ink2)
          TextButton(onClick = onRefreshLocation, modifier = Modifier.testTag("btn_emergency_refresh_gps")) { Text(if (isBangla) "আবার খুঁজুন" else "Find me again") }
          Text(
            if (isBangla) "SMS-এর জন্য মোবাইল নেটওয়ার্ক লাগে এবং খরচ হতে পারে। পাঠানো SMS ফেরত নেওয়া যায় না।"
            else "SMS needs mobile signal and may cost money. A sent message can’t be taken back.",
            style = MaterialTheme.typography.bodySmall, color = signals.ink2
          )
        }
      }
    }
  }
}

private fun receipt(state: EmergencyUiState, person: EmergencyContact) = state.lastReport?.recipientReports?.firstOrNull { it.contactId == person.id }

private fun hasFailed(state: EmergencyUiState, person: EmergencyContact) = receipt(state, person)?.let { it.failedParts > 0 || it.outcomeUnknown } == true

/** A planet lights up only when the network confirms, and turns gold only on a delivery receipt. */
private fun linkOf(state: EmergencyUiState, person: EmergencyContact, active: Boolean): LinkState {
  if (!active && !state.isDispatching) return LinkState.Sent       // ready to receive one
  val r = receipt(state, person)
  return when {
    r != null && r.totalParts > 0 && r.deliveredParts >= r.totalParts -> LinkState.Delivered
    r != null && r.totalParts > 0 && r.sentParts >= r.totalParts -> LinkState.Sent
    hasFailed(state, person) -> LinkState.Off
    else -> LinkState.Waiting
  }
}

private fun everyoneTold(state: EmergencyUiState, recipients: List<EmergencyContact>) =
  state.emergencyEventId.isNotBlank() && recipients.isNotEmpty() && recipients.all { linkOf(state, it, true) == LinkState.Delivered }

@Composable
private fun Recipients(state: EmergencyUiState, recipients: List<EmergencyContact>, active: Boolean, isBangla: Boolean) {
  Column(
    Modifier.fillMaxWidth().testTag("sms_status_card").clip(MaterialTheme.shapes.large).background(LocalMood.current.card).padding(horizontal = 18.dp, vertical = 10.dp)
  ) {
    if (recipients.isEmpty()) Text(
      if (isBangla) "কাউকে যোগ না করলেও নিচের নম্বরে ফোন করতে পারেন।" else "You can still call the numbers below.",
      style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp)
    )
    recipients.forEach { person ->
      val link = linkOf(state, person, active)
      val word = when {
        !active && !state.isDispatching -> if (isBangla) "পাবেন" else "Will be told"
        link == LinkState.Delivered -> if (isBangla) "পৌঁছেছে" else "Delivered"
        link == LinkState.Sent -> if (isBangla) "পাঠানো হয়েছে" else "Sent"
        link == LinkState.Off -> if (isBangla) "নিশ্চিত নয়, ফোন করুন" else "Not confirmed, call them"
        else -> if (isBangla) "অপেক্ষায়" else "Waiting"
      }
      Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlanetIcon(state.emergencyContacts.indexOf(person), size = 40.dp, link = link)
        Text(person.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(word, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 150.dp))
      }
    }
  }
}

@Composable
private fun Primary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Button(onClick = onClick, shape = CircleShape, modifier = modifier.fillMaxWidth().heightIn(min = 72.dp)) {
    Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
  }
}

@Composable
private fun DialTile(number: String, label: String, modifier: Modifier, onClick: () -> Unit) {
  Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = LocalMood.current.card, contentColor = MaterialTheme.colorScheme.onBackground, modifier = modifier.heightIn(min = 76.dp)) {
    Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      Text(number, style = MaterialTheme.typography.headlineMedium)
      Text(label, style = MaterialTheme.typography.labelMedium, color = Ramisa.signals.ink2, textAlign = TextAlign.Center)
    }
  }
}

private fun clock(seconds: Int) = "%02d:%02d".format(java.util.Locale.US, seconds / 60, seconds % 60)

private fun openDialer(context: Context, number: String) {
  if (number.isBlank()) return
  runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
}
