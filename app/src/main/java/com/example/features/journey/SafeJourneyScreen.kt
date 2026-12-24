package com.example.features.journey

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.location.EmergencyLocationManager
import com.example.domain.model.TravelMode
import com.example.ui.design.FilterChip
import com.example.ui.theme.SafeGreenContainer
import com.example.ui.theme.SafeGreenDark
import com.example.ui.theme.SafeGreenPrimary
import com.example.ui.theme.SafetyRedLight
import com.example.ui.theme.SafetyRedPrimary

/**
 * Unified journey & transit monitoring screen (merged Safe Journey + Ride Safety).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeJourneyScreen(
  viewModel: JourneyViewModel,
  onNavigateBack: () -> Unit,
  onTriggerSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val uiState by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  var confirmEnd by rememberSaveable { mutableStateOf(false) }
  val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    viewModel.useCurrentGpsLocation()
  }
  val scrollState = rememberScrollState()

  fun shareTripDetails() {
    val share = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, viewModel.buildShareTripText())
    }
    context.startActivity(Intent.createChooser(share, "Share journey & ride details"))
  }

  fun shareLiveLocation() {
    val share = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "RAMISA Live Location Share")
      putExtra(Intent.EXTRA_TEXT, viewModel.buildLiveShareText())
    }
    context.startActivity(Intent.createChooser(share, "Share live location"))
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Journey & Ride Monitor",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
        },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (onTriggerSos != null) {
            TextButton(onClick = onTriggerSos, modifier = Modifier.testTag("btn_journey_header_sos")) {
              Text("SOS", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onBackground,
          navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          actionIconContentColor = MaterialTheme.colorScheme.onBackground
        )
      )
    },
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(paddingValues)
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
      uiState.statusMessage?.let { message ->
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
        }
        Spacer(Modifier.height(12.dp))
      }

      if (uiState.isJourneyActive) {
        val active = uiState.activeJourney
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("active_journey_card"),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = SafeGreenContainer)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(SafeGreenPrimary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "JOURNEY MONITORING ACTIVE",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                  ),
                  color = SafeGreenDark
                )
              }

              Surface(shape = RoundedCornerShape(8.dp), color = SafeGreenDark) {
                Text(
                  text = "${uiState.expectedDurationMinutes}m ETA",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
              text = "${active?.startLocation ?: uiState.startLocation} → ${active?.destination ?: uiState.destination}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = SafeGreenDark
            )
            Text(
              text = "Mode: ${(active?.travelMode ?: uiState.travelMode).labelEn} • Elapsed: ${uiState.elapsedMinutes}m ${uiState.elapsedSeconds % 60}s",
              style = MaterialTheme.typography.bodySmall,
              color = SafeGreenDark.copy(alpha = 0.85f)
            )
            if (!active?.vehiclePlateNumber.isNullOrBlank()) {
              Text(
                text = "Vehicle / Plate: ${active?.vehiclePlateNumber}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = SafeGreenDark
              )
            }
            if (!active?.driverInfo.isNullOrBlank()) {
              Text(
                text = "Driver / Ride: ${active?.driverInfo}",
                style = MaterialTheme.typography.bodySmall,
                color = SafeGreenDark
              )
            }
            Text(
              text = active?.lastLocation?.description()?.let { "Last location: $it" }
                ?: "Waiting for device location",
              style = MaterialTheme.typography.bodySmall,
              color = SafeGreenDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            val progress = (uiState.elapsedSeconds / (uiState.expectedDurationMinutes * 60f)).coerceIn(0f, 1f)
            LinearProgressIndicator(
              progress = { progress },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
              color = SafeGreenPrimary,
              trackColor = SafeGreenDark.copy(alpha = 0.2f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
              onClick = ::shareTripDetails,
              modifier = Modifier.fillMaxWidth().testTag("btn_share_ride")
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Share vehicle & trip details")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Button(
                onClick = { viewModel.completeJourney() },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("btn_complete_journey"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SafeGreenDark)
              ) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Arrived · SMS", fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }

              OutlinedButton(
                onClick = { viewModel.triggerSafetyCheckPrompt(true) },
                modifier = Modifier
                  .height(48.dp)
                  .testTag("btn_test_safety_check"),
                shape = RoundedCornerShape(12.dp)
              ) {
                Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Check-in", fontSize = 13.sp)
              }
            }

            if (onTriggerSos != null) {
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = onTriggerSos,
                colors = ButtonDefaults.buttonColors(containerColor = SafetyRedPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("btn_ride_emergency_sos")
              ) {
                Icon(imageVector = Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("OPEN EMERGENCY SOS REVIEW", fontWeight = FontWeight.Bold)
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(
              onClick = { confirmEnd = true },
              modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
              Text("End journey", color = SafeGreenDark)
            }
          }
        }

        Spacer(modifier = Modifier.height(20.dp))
      }

      // Feature 6: Live location sharing (consent-based, manual share only)
      Card(
        modifier = Modifier.fillMaxWidth().testTag("card_live_location_sharing"),
        shape = RoundedCornerShape(16.dp)
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text("Live location sharing", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
              Text(
                "Creates a fresh Google Maps link with your GPS coordinates and trip summary. Nothing is sent until you tap Share.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = uiState.isLiveSharingEnabled,
              onCheckedChange = { viewModel.toggleLiveLocationSharing(it) },
              modifier = Modifier.testTag("switch_live_location_sharing")
            )
          }
          val previewLocation = uiState.activeJourney?.lastLocation?.takeIf { it.isAvailable }
            ?: EmergencyLocationManager.latestLocation.value?.takeIf { it.isAvailable }
          Text(
            previewLocation?.let {
              "Current coordinates: ${String.format(java.util.Locale.US, "%.5f, %.5f", it.latitude, it.longitude)} · ${it.addressName}"
            } ?: "Location unavailable — allow location permission and refresh before sharing.",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
          )
          uiState.liveShareUpdatedAtMillis?.let { updated ->
            val formatted = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(updated))
            Text(
              "Message prepared at $formatted · manual share only",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = viewModel::refreshLiveLocationShare,
              enabled = !uiState.isRefreshingLiveLocation,
              modifier = Modifier.weight(1f).testTag("btn_refresh_live_location")
            ) {
              Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (uiState.isRefreshingLiveLocation) "Refreshing…" else "Refresh GPS")
            }
            Button(
              onClick = ::shareLiveLocation,
              modifier = Modifier.weight(1f).testTag("btn_share_live_location")
            ) {
              Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Share live location")
            }
          }
          Text(
            "Shared details include your current coordinates and active trip. Share only with trusted contacts.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Text(
        text = "Journey & Transit Setup",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground
      )
      Text(
        text = "Track your travel time, log rickshaw/CNG/ride-share details, share live coordinates, and check in on arrival.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Spacer(modifier = Modifier.height(16.dp))

      OutlinedTextField(
        value = uiState.startLocation,
        onValueChange = viewModel::onStartLocationChanged,
        label = { Text("Starting Location (বর্তমান অবস্থান)") },
        placeholder = { Text("e.g. Mirpur 10, Dhaka") },
        leadingIcon = { Icon(imageVector = Icons.Default.LocationOn, contentDescription = null) },
        trailingIcon = {
          IconButton(
            onClick = {
              if (EmergencyLocationManager.hasLocationPermission(context)) viewModel.useCurrentGpsLocation()
              else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            },
            modifier = Modifier.testTag("btn_use_current_gps")
          ) {
            Icon(
              imageVector = Icons.Default.MyLocation,
              contentDescription = "Use Live GPS Location",
              tint = MaterialTheme.colorScheme.primary
            )
          }
        },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("input_start_loc")
      )

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = uiState.destination,
        onValueChange = viewModel::onDestinationChanged,
        label = { Text("Destination (গন্তব্য)") },
        placeholder = { Text("e.g. Dhaka University Campus") },
        leadingIcon = { Icon(imageVector = Icons.Default.Navigation, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("input_destination")
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "TRANSPORT MODE (পরিবহন মাধ্যম)",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(TravelMode.entries) { mode ->
          FilterChip(
            selected = uiState.travelMode == mode,
            onClick = { viewModel.onTravelModeSelected(mode) },
            label = { Text(mode.labelEn, fontSize = 12.sp) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimary
            )
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Optional Ride / Vehicle Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          }
          OutlinedTextField(
            value = uiState.vehiclePlateNumber,
            onValueChange = viewModel::onVehiclePlateChanged,
            label = { Text("Vehicle Plate / Rickshaw No. (নম্বর প্লেট)") },
            placeholder = { Text("e.g. Dhaka Metro-Tha 11-2233") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_plate_number")
          )
          OutlinedTextField(
            value = uiState.driverInfo,
            onValueChange = viewModel::onDriverInfoChanged,
            label = { Text("Driver / Ride-share Details") },
            placeholder = { Text("e.g. Pathao CNG / Driver name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_driver_info")
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "EXPECTED TRIP TIME (আনুমানিক সময়)",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        listOf(15, 30, 45, 60, 90).forEach { mins ->
          FilterChip(
            selected = uiState.expectedDurationMinutes == mins,
            onClick = { viewModel.onDurationChanged(mins) },
            label = { Text("${mins}m", fontSize = 12.sp) }
          )
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { viewModel.startJourney() },
          enabled = !uiState.isJourneyActive,
          modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .testTag("btn_start_journey"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
          Icon(imageVector = Icons.Outlined.Shield, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "START MONITOR",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
          )
        }
        OutlinedButton(
          onClick = ::shareTripDetails,
          modifier = Modifier.height(52.dp).testTag("btn_share_trip_draft"),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share")
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Reviewed Transit Reminders", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          Text("• Note Metro registration plates before boarding CNGs/rickshaws and share details via the Share button.", style = MaterialTheme.typography.bodySmall)
          Text("• Keep bags away from open side grills and sit near well-lit bus exits.", style = MaterialTheme.typography.bodySmall)
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  if (confirmEnd) AlertDialog(
    onDismissRequest = { confirmEnd = false },
    title = { Text("End this journey?") },
    text = { Text("This stops the arrival check and current trip tracking.") },
    confirmButton = {
      TextButton(onClick = { confirmEnd = false; viewModel.cancelJourney() }) { Text("End journey") }
    },
    dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep tracking") } }
  )

  if (uiState.isSafetyPromptVisible) {
    AlertDialog(
      onDismissRequest = { viewModel.triggerSafetyCheckPrompt(false) },
      icon = {
        Icon(
          imageVector = Icons.Default.Security,
          contentDescription = null,
          tint = SafeGreenPrimary,
          modifier = Modifier.size(36.dp)
        )
      },
      title = {
        Text(
          text = "Journey Safety Check-in",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text("Are you safe and on your expected route?", style = MaterialTheme.typography.bodyMedium)
          Text(
            text = "Check-in closes in ${uiState.promptCountdownSeconds} seconds. Tap ‘I need help’ to open SOS review.",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = SafetyRedLight
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { viewModel.confirmSafetyCheck(safe = true) },
          colors = ButtonDefaults.buttonColors(containerColor = SafeGreenPrimary),
          modifier = Modifier.testTag("btn_confirm_safe_check")
        ) {
          Text("Yes, I Am Safe")
        }
      },
      dismissButton = {
        Button(
          onClick = { viewModel.confirmSafetyCheck(safe = false, onTriggerSos = onTriggerSos) },
          colors = ButtonDefaults.buttonColors(containerColor = SafetyRedPrimary),
          modifier = Modifier.testTag("btn_trigger_sos_from_check")
        ) {
          Text("I Need Help!")
        }
      }
    )
  }
}
