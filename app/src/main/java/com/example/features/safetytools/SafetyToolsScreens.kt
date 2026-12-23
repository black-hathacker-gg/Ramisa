package com.example.features.safetytools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.RamisaSafetyEngine
import com.example.data.repository.AppSessionManager
import com.example.domain.model.AlertSeverity
import com.example.domain.model.DisasterAlert
import com.example.domain.model.DisasterType
import com.example.domain.model.PostIncidentCategory
import com.example.domain.model.PostIncidentResource
import com.example.domain.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Feature 2: Medical Emergency Mode
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalEmergencyModeScreen(
  viewModel: MedicalEmergencyModeViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  onEditProfile: (() -> Unit)? = null,
  onManageContacts: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  LaunchedEffect(viewModel) { viewModel.refreshProfile() }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("medical_emergency_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Medical Emergency Mode",
        subtitle = "Responder card, allergies & emergency contacts",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Card(Modifier.fillMaxWidth().testTag("card_medical_emergency")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.LocalHospital, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text("Show this card to responders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          Text("Saved on your device. Works for guests and offline.", style = MaterialTheme.typography.bodySmall)
          if (state.isLoading) Text("Loading medical profile…", style = MaterialTheme.typography.labelSmall)
          MedicalRow("Name", state.card.name.ifBlank { "Not set" })
          MedicalRow("Phone", state.card.phone.ifBlank { "Not set" })
          MedicalRow("Blood group", state.card.bloodGroup.ifBlank { "Unknown" })
          MedicalRow("Allergies", state.card.allergies.ifBlank { "None recorded" })
          MedicalRow("Medications", state.card.medications.ifBlank { "None recorded" })
          MedicalRow("Medical conditions", state.card.medicalConditions.ifBlank { "None recorded" })
          MedicalRow("Emergency notes", state.card.emergencyNote.ifBlank { "None recorded" })
          val guardian = listOf(state.card.guardianName, state.card.guardianPhone)
            .filter { it.isNotBlank() }.joinToString(" · ")
          MedicalRow("Guardian", guardian.ifBlank { "Not set" })
        }
      }

      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Emergency contacts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          if (state.card.emergencyContacts.isEmpty()) {
            Text("No contacts with call/SMS enabled. Add them in Emergency Contacts.", style = MaterialTheme.typography.bodySmall)
          }
          state.card.emergencyContacts.forEach { contact ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Text(
                "${contact.name} (${contact.relationship.ifBlank { "Contact" }}) · ${contact.phone}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall
              )
              TextButton(onClick = { openDialerSafe(context, contact.phone) }) { Text("Call") }
            }
          }
        }
      }

      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { openDialerSafe(context, "999") },
          modifier = Modifier.weight(1f).testTag("btn_medical_call_999"),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Call 999")
        }
        OutlinedButton(
          onClick = { openDialerSafe(context, "109") },
          modifier = Modifier.weight(1f).testTag("btn_medical_call_109")
        ) { Text("Call 109") }
      }

      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = { copyPlainText(context, "Medical emergency card", state.card.shareText) },
          modifier = Modifier.weight(1f).testTag("btn_medical_copy_card")
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Copy card")
        }
        OutlinedButton(
          onClick = {
            sharePlainText(context, "Share medical emergency card", "RAMISA Medical Emergency Card", state.card.shareText)
          },
          modifier = Modifier.weight(1f).testTag("btn_medical_share_card")
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Share card")
        }
      }

      if (onEditProfile != null || onManageContacts != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          onEditProfile?.let { edit ->
            OutlinedButton(
              onClick = edit,
              modifier = Modifier.weight(1f).testTag("btn_medical_edit_profile")
            ) { Text("Edit medical profile") }
          }
          onManageContacts?.let { manage ->
            OutlinedButton(
              onClick = manage,
              modifier = Modifier.weight(1f).testTag("btn_medical_manage_contacts")
            ) { Text("Manage contacts") }
          }
        }
      }

      if (onOpenSos != null) {
        Button(
          onClick = onOpenSos,
          modifier = Modifier.fillMaxWidth().testTag("btn_medical_open_sos")
        ) { Text("Open Universal SOS (review before sending)") }
      }
      Text(
        "This card does not diagnose or send messages. For immediate danger call 999 or open SOS and confirm.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun MedicalRow(label: String, value: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
  }
}

// ---------------------------------------------------------------------------
// Feature 3: AI Crash Detection
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashDetectionScreen(
  viewModel: CrashDetectionViewModel,
  onNavigateBack: () -> Unit,
  onTriggerSos: () -> Unit,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()

  DisposableEffect(viewModel) {
    onDispose { viewModel.stopMonitoring() }
  }
  LaunchedEffect(state.sosRequested) {
    if (state.sosRequested && viewModel.consumeSosRequest()) onTriggerSos()
  }

  if (state.showConfirmation) {
    val assessment = state.latestAssessment
    AlertDialog(
      onDismissRequest = viewModel::dismissConfirmation,
      modifier = Modifier.testTag("dialog_crash_confirmation"),
      title = { Text("Possible crash detected — do you need help?") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(assessment?.reason ?: "Impact-like motion was detected on this device.")
          assessment?.let {
            Text(
              "Impact: %.1f g · Rotation: %.1f rad/s · Post-impact still: %ds".format(
                Locale.US, it.impactG, it.rotationRadPerSec, (it.postImpactImmobileMs / 1000L).toInt()
              ),
              style = MaterialTheme.typography.bodySmall
            )
          }
          Text(
            "This is a sensor candidate only. Nothing has been sent or called. Confirm only if you need emergency help; otherwise dismiss.",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            "Prompt closes in ${state.confirmationSecondsRemaining}s. Expiry does not send SOS.",
            fontWeight = FontWeight.Bold
          )
        }
      },
      confirmButton = {
        Button(
          onClick = viewModel::confirmOpenSos,
          modifier = Modifier.testTag("confirm_crash_open_sos"),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) { Text("Yes, open SOS") }
      },
      dismissButton = {
        TextButton(
          onClick = viewModel::dismissConfirmation,
          modifier = Modifier.testTag("dismiss_crash_prompt")
        ) { Text("I'm safe / Cancel") }
      }
    )
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("crash_detection_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "AI Crash Detection",
        subtitle = "Sensor candidate prompt — never auto-SOS",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Crash Detection Monitor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Uses the phone's accelerometer and gyroscope on-device to find impact-like motion. " +
              "A candidate prompt always needs your explicit confirmation before opening SOS.",
            style = MaterialTheme.typography.bodySmall
          )
          if (!state.hasSensors) {
            Text("No accelerometer detected on this device.", color = MaterialTheme.colorScheme.error)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { if (state.isMonitoring) viewModel.stopMonitoring() else viewModel.startMonitoring() },
              enabled = state.hasSensors,
              modifier = Modifier.testTag("toggle_crash_monitoring")
            ) { Text(if (state.isMonitoring) "Stop monitoring" else "Start monitoring") }
            OutlinedButton(
              onClick = viewModel::simulateCrash,
              modifier = Modifier.testTag("btn_simulate_crash")
            ) { Text("Simulate crash") }
          }
          Text(state.statusMessage, style = MaterialTheme.typography.bodySmall)
        }
      }

      state.latestAssessment?.let { assessment ->
        Card(
          Modifier.fillMaxWidth().testTag("card_crash_assessment"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Latest crash candidate", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text("Severity: ${assessment.severity} · Confidence ${(assessment.confidence * 100).toInt()}%")
            Text(assessment.reason)
            Text(
              "Requires confirmation: ${assessment.requiresUserConfirmation} · Auto SOS: ${assessment.canAutoTriggerSos}",
              style = MaterialTheme.typography.bodySmall
            )
            Text(
              "If you are injured, call 999 or use the SOS screen and confirm.",
              style = MaterialTheme.typography.bodySmall
            )
          }
        }
      }

      Button(
        onClick = onTriggerSos,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().testTag("btn_crash_manual_sos")
      ) { Text("Open Universal SOS manually") }

      Text(
        "Like all RAMISA AI helpers, crash detection never blocks, delays, or autonomously sends SOS.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 4: Fire & Disaster Alerts
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisasterAlertsScreen(
  viewModel: DisasterAlertsViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  state.selectedAlert?.let { alert ->
    AlertDialog(
      onDismissRequest = viewModel::clearSelectedAlert,
      modifier = Modifier.testTag("dialog_disaster_detail"),
      title = { Text(alert.titleEn) },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("${alert.severity.labelEn} · ${alert.type.labelEn} · ${alert.area}", fontWeight = FontWeight.Bold)
          Text(alert.titleBn, style = MaterialTheme.typography.bodySmall)
          Text(alert.messageEn)
          Text(alert.messageBn, style = MaterialTheme.typography.bodySmall)
          Text("Safety checklist:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
          alert.checklistEn.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
          alert.checklistBn.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
          Text("Source: ${alert.source}", style = MaterialTheme.typography.labelSmall)
          Text(
            "Expires: ${SimpleDateFormat("HH:mm", Locale.US).format(Date(alert.expiresAtMillis))}",
            style = MaterialTheme.typography.labelSmall
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { openDialerSafe(context, "999") },
          modifier = Modifier.testTag("btn_disaster_detail_call_999")
        ) { Text("Call 999") }
      },
      dismissButton = { TextButton(onClick = viewModel::clearSelectedAlert) { Text("Close") } }
    )
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("disaster_alerts_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Fire & Disaster Alerts",
        subtitle = "Offline advisories, checklists & hotlines",
        onNavigateBack = onNavigateBack,
        actions = {
          if (onOpenSos != null) {
            TextButton(onClick = onOpenSos, modifier = Modifier.testTag("btn_disaster_header_sos")) {
              Text("SOS", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Spacer(Modifier.height(4.dp))
      OutlinedTextField(
        value = state.query,
        onValueChange = viewModel::updateQuery,
        label = { Text("Filter by area or advisory") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("input_disaster_search")
      )
      Text("Quick area filter", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val quickAreas = listOf("" to "All areas", "Dhaka" to "Dhaka", "Sylhet" to "Sylhet", "Coastal" to "Coastal", "National" to "National")
        items(quickAreas) { (value, label) ->
          FilterChip(
            selected = state.query.equals(value, ignoreCase = true) || (value.isEmpty() && state.query.isBlank()),
            onClick = { viewModel.updateQuery(value) },
            label = { Text(label) },
            modifier = Modifier.testTag("chip_disaster_area_${value.ifBlank { "all" }.lowercase(Locale.US)}")
          )
        }
      }
      Text("Disaster type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DisasterType.entries) { type ->
          FilterChip(
            selected = state.selectedType == type,
            onClick = { viewModel.toggleType(type) },
            label = { Text(type.labelEn) },
            modifier = Modifier.testTag("chip_disaster_${type.name.lowercase()}")
          )
        }
      }
      Text("Severity", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(AlertSeverity.entries) { severity ->
          FilterChip(
            selected = state.selectedSeverity == severity,
            onClick = { viewModel.toggleSeverity(severity) },
            label = { Text(severity.labelEn) },
            modifier = Modifier.testTag("chip_severity_${severity.name.lowercase()}")
          )
        }
      }
      Text(
        "Offline demo advisories based on public Bangladesh guidance. Always follow official BMD/FFWC/999 updates when available.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      if (state.filteredAlerts.isEmpty()) {
        Text("No active advisories match your filter.", modifier = Modifier.padding(vertical = 16.dp))
      }
      state.filteredAlerts.forEach { alert ->
        DisasterAlertCard(alert = alert, onClick = { viewModel.selectAlert(alert) })
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { openDialerSafe(context, "999") },
          modifier = Modifier.weight(1f).testTag("btn_disaster_call_999"),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Call 999")
        }
        OutlinedButton(
          onClick = viewModel::refresh,
          modifier = Modifier.weight(1f).testTag("btn_disaster_refresh")
        ) { Text("Refresh advisories") }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}

@Composable
private fun DisasterAlertCard(alert: DisasterAlert, onClick: () -> Unit) {
  val accent = when (alert.severity) {
    AlertSeverity.CRITICAL -> MaterialTheme.colorScheme.error
    AlertSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.primary
  }
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().testTag("card_disaster_${alert.id}")
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.16f)) {
          Text(
            alert.severity.labelEn.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
          )
        }
        Text(alert.type.labelEn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Text("· ${alert.area}", style = MaterialTheme.typography.labelMedium)
      }
      Text(alert.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(alert.titleBn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(alert.messageEn, style = MaterialTheme.typography.bodySmall, maxLines = 3)
      Text("Tap for bilingual checklist & source", style = MaterialTheme.typography.labelSmall, color = accent)
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 7: Vehicle Breakdown Assistance
// ---------------------------------------------------------------------------

private val breakdownProblemTypes = listOf(
  "Flat tyre / puncture",
  "Battery / engine failure",
  "Overheating / smoke",
  "Fuel shortage",
  "Accident / breakdown",
  "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakdownAssistanceScreen(
  viewModel: BreakdownAssistanceViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("breakdown_assistance_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Vehicle Breakdown Help",
        subtitle = "Roadside safety checklist & assistance",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.DirectionsCar, contentDescription = null)
            Text("Breakdown details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          OutlinedTextField(
            value = state.vehicleDescription,
            onValueChange = viewModel::updateVehicleDescription,
            label = { Text("Vehicle description / plate") },
            placeholder = { Text("e.g. White sedan, plate 123456") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_breakdown_vehicle")
          )
          Text("Problem type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(breakdownProblemTypes) { problem ->
              FilterChip(
                selected = state.problemType == problem,
                onClick = { viewModel.updateProblemType(problem) },
                label = { Text(problem, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("chip_breakdown_${problem.take(10).lowercase().replace(' ', '_').replace('/', '_')}")
              )
            }
          }
          OutlinedTextField(
            value = state.note,
            onValueChange = viewModel::updateNote,
            label = { Text("Optional note / landmark") },
            modifier = Modifier.fillMaxWidth().testTag("input_breakdown_note")
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = viewModel::useCurrentLocation,
              enabled = !state.isLocating,
              modifier = Modifier.weight(1f).testTag("btn_breakdown_gps")
            ) {
              Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(4.dp))
              Text(if (state.isLocating) "Locating…" else "Add location")
            }
            Button(
              onClick = viewModel::generateAssistance,
              modifier = Modifier.weight(1f).testTag("btn_breakdown_generate")
            ) { Text("Build help request") }
          }
          state.locationMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
      }

      state.bundle?.let { bundle ->
        Card(
          Modifier.fillMaxWidth().testTag("card_breakdown_result"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Roadside safety checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            bundle.safetyChecklist.forEachIndexed { index, step ->
              Text("${index + 1}. $step", style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = { copyPlainText(context, "Breakdown request", bundle.shareMessage) },
                modifier = Modifier.weight(1f).testTag("btn_breakdown_copy")
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Copy")
              }
              Button(
                onClick = {
                  sharePlainText(context, "Share breakdown request", "RAMISA Breakdown Assistance", bundle.shareMessage)
                },
                modifier = Modifier.weight(1f).testTag("btn_breakdown_share")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Share")
              }
            }
          }
        }
      }

      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Official hotlines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          RamisaSafetyEngine.BREAKDOWN_HOTLINES.forEach { hotline ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                Text("${hotline.labelEn} (${hotline.labelBn})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text("${hotline.number} · ${hotline.purposeEn}", style = MaterialTheme.typography.labelSmall)
              }
              TextButton(
                onClick = { openDialerSafe(context, hotline.number) },
                modifier = Modifier.testTag("btn_breakdown_call_${hotline.number}")
              ) { Text("Call") }
            }
          }
        }
      }

      if (onOpenSos != null) {
        Button(
          onClick = onOpenSos,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().testTag("btn_breakdown_open_sos")
        ) { Text("If anyone is hurt or in danger — open SOS") }
      }
      Text(
        "Only accept help from verified providers or official highway police and confirm charges before towing.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 8: Missing Person Mode
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissingPersonScreen(
  viewModel: MissingPersonViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("missing_person_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Missing Person Mode",
        subtitle = "Rapid alert, GD draft & helplines",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        "Do not wait 24 hours to report a missing child or vulnerable adult. Call 999 and Child Helpline 1098 immediately if there is any risk.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.SemiBold
      )
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Person, contentDescription = null)
            Text("Person details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          OutlinedTextField(state.fullName, viewModel::updateFullName, label = { Text("Full name *") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_missing_name"))
          OutlinedTextField(state.age, viewModel::updateAge, label = { Text("Age") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_missing_age"))
          OutlinedTextField(state.physicalDescription, viewModel::updatePhysicalDescription,
            label = { Text("Physical description (height, hair, identifying marks)") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_description"))
          OutlinedTextField(state.clothingDescription, viewModel::updateClothingDescription,
            label = { Text("Clothing when last seen") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_clothing"))
          OutlinedTextField(state.lastSeenLocation, viewModel::updateLastSeenLocation,
            label = { Text("Last seen location *") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_location"))
          OutlinedTextField(state.lastSeenTime, viewModel::updateLastSeenTime,
            label = { Text("Last seen date & time") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_time"))
          OutlinedTextField(state.medicalNotes, viewModel::updateMedicalNotes,
            label = { Text("Medical / vulnerability notes") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_medical"))
          OutlinedTextField(state.guardianName, viewModel::updateGuardianName,
            label = { Text("Guardian / reporter name") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_missing_guardian"))
          OutlinedTextField(state.guardianPhone, viewModel::updateGuardianPhone,
            label = { Text("Guardian / reporter phone") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().testTag("input_missing_phone"))
          OutlinedTextField(state.additionalInfo, viewModel::updateAdditionalInfo,
            label = { Text("Additional info (possible route, transport)") },
            modifier = Modifier.fillMaxWidth().testTag("input_missing_extra"))
          state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = viewModel::loadSample,
              modifier = Modifier.weight(1f).testTag("btn_missing_sample")
            ) { Text("Load sample") }
            Button(
              onClick = { viewModel.generateAlert() },
              modifier = Modifier.weight(1f).testTag("btn_missing_generate")
            ) { Text("Generate alert & GD") }
          }
        }
      }

      state.generatedDocuments?.let { docs ->
        Card(
          Modifier.fillMaxWidth().testTag("card_missing_documents"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Shareable missing alert", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(docs.shareMessage, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = { copyPlainText(context, "Missing person alert", docs.shareMessage) },
                modifier = Modifier.weight(1f).testTag("btn_missing_copy_alert")
              ) { Text("Copy alert") }
              Button(
                onClick = {
                  sharePlainText(context, "Share missing person alert", "MISSING PERSON ALERT", docs.shareMessage)
                },
                modifier = Modifier.weight(1f).testTag("btn_missing_share_alert")
              ) { Text("Share alert") }
            }
            Text("General Diary (GD) draft", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(docs.gdDraft, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
              onClick = { copyPlainText(context, "GD draft", docs.gdDraft) },
              modifier = Modifier.fillMaxWidth().testTag("btn_missing_copy_gd")
            ) { Text("Copy GD draft for police station") }
            Text("Helplines: ${docs.helplines.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { openDialerSafe(context, "999") },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.weight(1f).testTag("btn_missing_call_999")
        ) { Text("Call 999") }
        OutlinedButton(
          onClick = { openDialerSafe(context, "1098") },
          modifier = Modifier.weight(1f).testTag("btn_missing_call_1098")
        ) { Text("Call 1098") }
      }
      if (onOpenSos != null) {
        OutlinedButton(
          onClick = onOpenSos,
          modifier = Modifier.fillMaxWidth().testTag("btn_missing_open_sos")
        ) { Text("Open SOS for immediate danger") }
      }
      if (state.savedAlerts.isNotEmpty()) {
        Text("Alerts generated on this device: ${state.savedAlerts.size}", style = MaterialTheme.typography.labelSmall)
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 19: Offline Emergency Mode
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineEmergencyModeScreen(
  onNavigateBack: () -> Unit,
  onOpenSos: () -> Unit,
  viewModel: OfflineEmergencyViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
  onOpenOfflineMaps: (() -> Unit)? = null,
  onOpenContacts: (() -> Unit)? = null,
  onOpenMeshPreview: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsState()
  val card = state.card
  val quickGuides = remember {
    RamisaSafetyEngine.VERIFIED_EMERGENCY_KNOWLEDGE.filter {
      it.id in setOf("vk_fire", "vk_flood", "vk_bleeding", "vk_road_accident")
    }
  }

  LaunchedEffect(viewModel) { viewModel.refresh() }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("offline_emergency_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Offline Emergency Mode",
        subtitle = "Device-only first aid, card & hotlines",
        onNavigateBack = onNavigateBack,
        actions = {
          TextButton(onClick = onOpenSos, modifier = Modifier.testTag("btn_offline_header_sos")) {
            Text("SOS", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
          }
        }
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Card(
        Modifier.fillMaxWidth().testTag("card_offline_status"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (state.isOnline) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
              else MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
            ) {
              Text(
                if (state.isOnline) "ONLINE (offline cache ready)" else "OFFLINE MODE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }
          Text("Available without internet or API keys", fontWeight = FontWeight.Bold)
          Text(
            "This screen uses bundled guidance and your saved profile. Voice calls to 999/109/1098 use your phone's cellular service if available; VPN/data is not required.",
            style = MaterialTheme.typography.bodySmall
          )
        }
      }

      Text("Emergency dialer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
          listOf(
            "999" to "Emergency",
            "109" to "Violence support",
            "1098" to "Child help",
            "16699" to "Legal aid",
            "16036" to "Highway police"
          )
        ) { (number, label) ->
          OutlinedButton(
            onClick = { openDialerSafe(context, number) },
            modifier = Modifier.testTag("btn_offline_call_$number")
          ) {
            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("$label · $number")
          }
        }
      }

      Card(Modifier.fillMaxWidth().testTag("card_offline_contacts")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Saved trusted contacts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          if (state.emergencyContacts.isEmpty()) {
            Text(
              "No contacts saved on this device yet. Add trusted contacts to call or SMS them offline.",
              style = MaterialTheme.typography.bodySmall
            )
          } else {
            state.emergencyContacts.forEach { contact ->
              Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                  "${contact.name} (${contact.relationship.ifBlank { "Contact" }}) · ${contact.phone}",
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { openDialerSafe(context, contact.phone) }) { Text("Call") }
              }
            }
          }
          onOpenContacts?.let { open ->
            OutlinedButton(
              onClick = open,
              modifier = Modifier.fillMaxWidth().testTag("btn_offline_manage_contacts")
            ) { Text("Manage emergency contacts") }
          }
        }
      }

      Card(Modifier.fillMaxWidth().testTag("card_offline_medical")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Offline medical card", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("${card.name.ifBlank { "Not set" }} · Blood ${card.bloodGroup.ifBlank { "Unknown" }}")
          Text("Allergies: ${card.allergies.ifBlank { "None recorded" }}", style = MaterialTheme.typography.bodySmall)
          Text("Medications: ${card.medications.ifBlank { "None recorded" }}", style = MaterialTheme.typography.bodySmall)
          Text("Conditions: ${card.medicalConditions.ifBlank { "None recorded" }}", style = MaterialTheme.typography.bodySmall)
          Text("Notes: ${card.emergencyNote.ifBlank { "None recorded" }}", style = MaterialTheme.typography.bodySmall)
          Text("Guardian: ${listOf(card.guardianName, card.guardianPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not set" }}",
            style = MaterialTheme.typography.bodySmall)
          OutlinedButton(
            onClick = { copyPlainText(context, "Offline medical card", card.shareText) },
            modifier = Modifier.testTag("btn_offline_copy_card")
          ) { Text("Copy medical card") }
        }
      }

      if (onOpenOfflineMaps != null || onOpenMeshPreview != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          onOpenOfflineMaps?.let { open ->
            OutlinedButton(
              onClick = open,
              modifier = Modifier.weight(1f).testTag("btn_offline_open_maps")
            ) { Text("Saved maps") }
          }
          onOpenMeshPreview?.let { open ->
            OutlinedButton(
              onClick = open,
              modifier = Modifier.weight(1f).testTag("btn_offline_open_mesh")
            ) { Text("Offline mesh") }
          }
        }
      }

      Text("Bundled first-aid & disaster steps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      quickGuides.forEach { guide ->
        Card(Modifier.fillMaxWidth().testTag("card_offline_guide_${guide.id}")) {
          Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${guide.titleEn} · ${guide.titleBn}", fontWeight = FontWeight.Bold)
            guide.stepsEn.forEachIndexed { i, step -> Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall) }
            Text("Source: ${guide.source} (${guide.sourceUrl}) · ${guide.reviewed}", style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      Button(
        onClick = onOpenSos,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().testTag("btn_offline_open_sos")
      ) { Text("Open Universal SOS (review & confirm)") }
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 20: Post-Incident Assistance
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostIncidentSupportScreen(
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val resources = remember { RamisaSafetyEngine.postIncidentResources() }
  val checklist = remember { RamisaSafetyEngine.postIncidentRecoveryChecklist() }
  var checked by remember { mutableStateOf(setOf<Int>()) }
  var selectedCategory by remember { mutableStateOf<PostIncidentCategory?>(null) }
  val visibleResources = if (selectedCategory == null) resources else resources.filter { it.category == selectedCategory }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("post_incident_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Post-Incident Assistance",
        subtitle = "Medical, legal, counseling & shelter support",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        "You have already taken the most important step. Use this hub after the immediate danger has passed to get care, preserve evidence, and understand your options.",
        style = MaterialTheme.typography.bodySmall
      )
      Text("Recovery checklist", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Card(Modifier.fillMaxWidth().testTag("card_post_incident_checklist")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          checklist.forEachIndexed { index, step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = index in checked,
                onCheckedChange = { isChecked ->
                  checked = if (isChecked) checked + index else checked - index
                },
                modifier = Modifier.testTag("check_post_incident_$index")
              )
              Text("$step", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
          }
        }
      }

      Text("Support resources", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text("All") },
            modifier = Modifier.testTag("chip_post_incident_all")
          )
        }
        items(PostIncidentCategory.entries) { category ->
          FilterChip(
            selected = selectedCategory == category,
            onClick = { selectedCategory = if (selectedCategory == category) null else category },
            label = { Text(category.labelEn) },
            modifier = Modifier.testTag("chip_post_incident_${category.name.lowercase()}")
          )
        }
      }

      visibleResources.forEach { resource ->
        PostIncidentResourceCard(resource = resource, onCall = { openDialerSafe(context, resource.contact) })
      }

      if (checked.size == checklist.size) {
        Text("Recovery checklist complete — keep follow-up dates and reference numbers safe.",
          style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}

@Composable
private fun PostIncidentResourceCard(resource: PostIncidentResource, onCall: () -> Unit) {
  Card(Modifier.fillMaxWidth().testTag("card_post_resource_${resource.id}")) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text("${resource.category.labelEn} · ${resource.category.labelBn}", style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
      Text(resource.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(resource.description, style = MaterialTheme.typography.bodySmall)
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${resource.contact} · ${resource.hours}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        TextButton(
          onClick = onCall,
          modifier = Modifier.testTag("btn_post_call_${resource.id}")
        ) {
          Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(Modifier.size(4.dp))
          Text("Call")
        }
      }
    }
  }
}
