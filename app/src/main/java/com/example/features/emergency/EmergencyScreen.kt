package com.example.features.emergency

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.ai.RamisaSafetyEngine
import com.example.core.location.EmergencyLocationManager
import com.example.domain.model.EmergencyStatus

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
  var confirmSend by remember { mutableStateOf(false) }
  val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    viewModel.refreshPermissions()
  }
  val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    viewModel.refreshLocation()
  }
  fun refreshLocation() {
    if (EmergencyLocationManager.hasLocationPermission(context)) viewModel.refreshLocation()
    else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
  }
  val enabledContacts = state.emergencyContacts.filter { it.smsEnabled }

  Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(if (state.status == EmergencyStatus.IDLE) "Universal SOS" else "Emergency SMS status",
        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.testTag("emergency_title"))
      Text("One universal SOS flow for medical, unsafe ride, street threat, disaster, road crash, or cyber emergencies.")
      Text("Review your recipients, location, and call options before anything is sent.")
      if (state.emergencyEventId.isNotBlank()) Text("Alert active • ${state.elapsedSeconds}s")
      Card(Modifier.fillMaxWidth().testTag("sms_status_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(state.smsStatusSummary, fontWeight = FontWeight.SemiBold)
          Text("Network send confirmations: ${state.contactsNotifiedCount} • Delivery confirmations: ${state.deliveredCount}")
          Text("Sending and delivery are different. A network send confirmation does not mean a guardian has read your message.",
            style = MaterialTheme.typography.bodySmall)
          state.lastReport?.recipientReports?.forEach { recipient ->
            Text("${recipient.contactName}: ${recipient.sentParts}/${recipient.totalParts} parts sent, ${recipient.deliveredParts} delivered" +
              if (recipient.outcomeUnknown) " • outcome unknown" else "")
            recipient.errors.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
          }
        }
      }
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(state.locationLabel)
          if (state.location.isAvailable) Text("Coordinates: ${state.location.latitude}, ${state.location.longitude}")
          OutlinedButton(onClick = ::refreshLocation, modifier = Modifier.testTag("btn_emergency_refresh_gps")) {
            Text("Refresh device location")
          }
        }
      }
      Text("SMS-enabled contacts: ${enabledContacts.size}")
      enabledContacts.forEach { Text("${it.name} • ${it.phone}") }
      if (enabledContacts.isEmpty()) Text("Add a contact and enable SMS in Emergency Contacts before sending.",
        color = MaterialTheme.colorScheme.error)
      if (onManageContacts != null && enabledContacts.isEmpty()) {
        OutlinedButton(onClick = onManageContacts, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
          Text("Manage contacts")
        }
      }
      Button(onClick = {
        val hasSms = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (!hasSms) smsPermission.launch(Manifest.permission.SEND_SMS) else confirmSend = true
      }, enabled = enabledContacts.isNotEmpty() && !state.isDispatching && !state.isSmsFallbackQueued,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_resend_sim_sms")) {
        Text(if (!state.isSmsPermissionGranted) "Allow SMS permission" else if (state.emergencyEventId.isBlank())
          "Send emergency SMS" else "Send another SMS…")
      }
      Text("SMS requires cellular service and may incur carrier charges. If location cannot be obtained, the message says it is unavailable.",
        style = MaterialTheme.typography.bodySmall)
      Text("Emergency phone numbers", style = MaterialTheme.typography.titleMedium)
      Text("These buttons open your phone's dialer. You choose whether to place the call.", style = MaterialTheme.typography.bodySmall)
      OutlinedButton(onClick = { openDialer(context, "999") }, modifier = Modifier.fillMaxWidth().testTag("btn_call_999")) { Text("Open dialer: 999") }
      OutlinedButton(onClick = { openDialer(context, "109") }, modifier = Modifier.fillMaxWidth().testTag("btn_call_109")) { Text("Open dialer: 109") }
      OutlinedButton(onClick = { openDialer(context, "1098") }, modifier = Modifier.fillMaxWidth().testTag("btn_call_1098")) { Text("Open dialer: 1098") }
      state.primaryContact?.let { primary ->
        OutlinedButton(onClick = { openDialer(context, primary.phone) }, modifier = Modifier.fillMaxWidth().testTag("btn_call_primary_contact")) {
          Text("Open dialer: ${primary.name}")
        }
      }
      if (state.emergencyEventId.isNotBlank()) Button(onClick = { viewModel.showResolveDialog(true) },
        modifier = Modifier.fillMaxWidth().testTag("btn_resolve_sos")) { Text("I am safe • resolve emergency") }
      Card(Modifier.fillMaxWidth().testTag("card_incident_summary_assistant")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Incident summary helper (optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("Classifies your situation and builds a brief SMS/report note for your review. Never delays or auto-sends SOS.",
            style = MaterialTheme.typography.bodySmall)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(RamisaSafetyEngine.IncidentSituation.entries) { situation ->
              FilterChip(
                selected = state.selectedSituation == situation,
                onClick = { viewModel.selectIncidentSituation(situation) },
                label = { Text(situation.labelEn) }
              )
            }
          }
          OutlinedTextField(
            value = state.incidentNoteDraft,
            onValueChange = viewModel::updateIncidentNoteDraft,
            label = { Text("Optional context (vehicle, landmark, injury)") },
            modifier = Modifier.fillMaxWidth().testTag("input_incident_context"),
            singleLine = true
          )
          Text("Category: ${state.incidentSummary.categoryLabel}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
          Text("Response domain: ${state.incidentSummary.domainLabel}", style = MaterialTheme.typography.bodySmall)
          Text(state.incidentSummary.conciseSmsSummary, style = MaterialTheme.typography.bodySmall)
          Text("Classification basis: ${state.incidentSummary.transparentBasis}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("RAMISA Incident Summary", state.incidentSummary.detailedSummary))
                Toast.makeText(context, "Incident summary copied", Toast.LENGTH_SHORT).show()
              },
              modifier = Modifier.testTag("btn_copy_incident_summary")
            ) { Text("Copy full summary") }
          }
        }
      }

      if (onOpenMedicalMode != null || onOpenVoiceReport != null || onOpenDisasterAlerts != null ||
        onOpenOfflineMode != null || onOpenPostIncident != null
      ) {
        Card(Modifier.fillMaxWidth().testTag("card_universal_sos_actions")) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Emergency actions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("These tools work offline and never send SOS on their own.", style = MaterialTheme.typography.bodySmall)
            onOpenMedicalMode?.let { open ->
              OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("btn_sos_open_medical")) {
                Text("Medical Emergency Mode")
              }
            }
            onOpenVoiceReport?.let { open ->
              OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("btn_sos_open_voice_report")) {
                Text("Voice-to-Incident Report")
              }
            }
            onOpenDisasterAlerts?.let { open ->
              OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("btn_sos_open_disaster_alerts")) {
                Text("Fire & Disaster Alerts")
              }
            }
            onOpenOfflineMode?.let { open ->
              OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("btn_sos_open_offline_mode")) {
                Text("Offline Emergency Mode")
              }
            }
            onOpenPostIncident?.let { open ->
              OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().testTag("btn_sos_open_post_incident")) {
                Text("Post-Incident Assistance")
              }
            }
          }
        }
      }
    }
  }
  if (confirmSend) AlertDialog(onDismissRequest = { confirmSend = false },
    title = { Text("Send emergency SMS?") }, text = {
      val attachedNote = state.incidentSummary.conciseSmsSummary
      Text("This sends an SOS${if (state.location.isAvailable) " with your device location" else " (location may be unavailable)"} to ${enabledContacts.joinToString { it.name }}." +
        "\n\nAttached summary: $attachedNote" +
        if (state.emergencyEventId.isNotBlank()) "\n\nThis is a new send; previous messages cannot be recalled." else "\n\nNo phone call is placed.")
    }, confirmButton = { Button(onClick = { confirmSend = false; viewModel.triggerSos(note = state.incidentSummary.conciseSmsSummary, autoCall = false) },
      modifier = Modifier.testTag("confirm_send_sms")) { Text("Send SMS now") } },
    dismissButton = { TextButton(onClick = { confirmSend = false }) { Text("Cancel") } })
  if (state.isResolveDialogVisible) AlertDialog(onDismissRequest = { viewModel.showResolveDialog(false) },
    title = { Text("Resolve emergency") }, text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Enter the safety PIN you configured in your profile. This closes the alert; already submitted SMS cannot be recalled.")
        OutlinedTextField(state.enteredPin, viewModel::onPinEntered, label = { Text("Safety PIN") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          visualTransformation = PasswordVisualTransformation(), singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_resolve_pin"))
        state.pinErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      }
    }, confirmButton = { Button(onClick = { viewModel.resolveEmergency(onResolveEmergency) },
      modifier = Modifier.testTag("dialog_btn_confirm_resolve")) { Text("Confirm safe") } },
    dismissButton = { TextButton(onClick = { viewModel.showResolveDialog(false) }) { Text("Cancel") } })
}

private fun openDialer(context: Context, number: String) {
  if (number.isBlank()) return
  runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
}
