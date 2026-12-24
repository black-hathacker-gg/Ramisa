package com.example.features.map

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.location.EmergencyLocationManager
import com.example.domain.model.HazardCategory
import com.example.domain.model.HazardReport
import com.example.ui.design.StatusLine
import com.example.ui.design.LinkState
import com.example.ui.theme.Ramisa
import com.example.domain.model.HazardVerificationStatus
import com.example.features.places.SafePlacesContent
import com.example.features.places.SafePlacesViewModel
import com.example.ui.design.FilterChip
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng

private enum class MapHubTab(val title: String) {
  HAZARDS("Hazard Map"),
  SAFE_PLACES("Safe Places"),
  OFFLINE_MAPS("Offline Maps")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DangerMapScreen(
  viewModel: DangerMapViewModel,
  onNavigateBack: () -> Unit,
  onTriggerSos: () -> Unit = {},
  initialTab: Int = 0,
  safePlacesViewModel: SafePlacesViewModel = viewModel(),
  offlineMapsViewModel: OfflineMapsViewModel = viewModel(),
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
  val permissionRequest = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    if (grants.values.any { it }) viewModel.refreshLocation() else viewModel.locationDenied()
  }

  LaunchedEffect(Unit) {
    if (EmergencyLocationManager.hasLocationPermission(context)) {
      viewModel.refreshLocation(recenter = false)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(snackbar) },
    topBar = {
      TopAppBar(
        title = { Text("Safety map & places") },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (selectedTab == 0) {
            IconButton(
              onClick = {
                val location = state.deviceLocation
                if (location != null && viewModel.isFresh(location)) {
                  viewModel.openReportDialog(LatLng(location.latitude, location.longitude))
                } else {
                  scope.launch { snackbar.showSnackbar("Press and hold a spot on the map to log a time-limited report.") }
                }
              },
              modifier = Modifier.testTag("btn_report_unsafe_spot")
            ) {
              Icon(Icons.Default.AddLocation, contentDescription = "Report a hazard")
            }
          }
          TextButton(onClick = onTriggerSos) {
            Text("SOS", color = MaterialTheme.colorScheme.error)
          }
        }
      )
    }
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      TabRow(selectedTabIndex = selectedTab) {
        MapHubTab.entries.forEachIndexed { index, tab ->
          Tab(
            selected = selectedTab == index,
            onClick = { selectedTab = index },
            text = { Text(tab.title) },
            modifier = Modifier.testTag("tab_map_${tab.name.lowercase()}")
          )
        }
      }
      when (MapHubTab.entries[selectedTab]) {
        MapHubTab.HAZARDS -> HazardMapContent(
          state = state,
          viewModel = viewModel,
          onRequestLocation = {
            if (EmergencyLocationManager.hasLocationPermission(context)) viewModel.refreshLocation()
            else permissionRequest.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
          },
          snackbar = snackbar,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
        MapHubTab.SAFE_PLACES -> SafePlacesContent(
          viewModel = safePlacesViewModel,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
        MapHubTab.OFFLINE_MAPS -> OfflineMapsContent(
          viewModel = offlineMapsViewModel,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
      }
    }
  }
}

@Composable
internal fun HazardMapContent(
  state: DangerMapUiState,
  viewModel: DangerMapViewModel,
  onRequestLocation: () -> Unit,
  snackbar: SnackbarHostState,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val now = System.currentTimeMillis()
  val pendingDraft by HazardDraftBridge.pendingDraft.collectAsStateWithLifecycle()

  LazyColumn(
    modifier = modifier.padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    pendingDraft?.let { draft ->
      item("pending_multimodal_draft") {
        OutlinedCard(
          modifier = Modifier.fillMaxWidth().testTag("banner_multimodal_draft")
        ) {
          Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              "Pre-filled hazard draft ready",
              style = MaterialTheme.typography.titleSmall
            )
            Text(
              "${draft.hazardLabelEn}: ${draft.suggestedTitle}. Long-press the map or tap + to place and review before saving.",
              style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val target = state.deviceLocation?.let { LatLng(it.latitude, it.longitude) }
                    ?: LatLng(23.7508, 90.3910)
                  viewModel.openReportDialog(target)
                },
                modifier = Modifier.testTag("btn_apply_multimodal_draft")
              ) { Text("Review & report") }
              TextButton(
                onClick = { HazardDraftBridge.clear() },
                modifier = Modifier.testTag("btn_dismiss_multimodal_draft")
              ) { Text("Dismiss") }
            }
          }
        }
      }
    }
    item {
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = viewModel::setSearchQuery,
        label = { Text("Search active hazard reports") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("input_search_hazards")
      )
    }
    item {
      val mapPoints = remember(state.filteredReports, state.selectedReport) {
        state.filteredReports.map { report ->
          MapPoint(
            id = report.id,
            coordinates = LatLng(report.latitude, report.longitude),
            color = report.verificationStatus.pinColor(),
            selected = state.selectedReport?.id == report.id
          )
        }
      }
      Box(Modifier.fillMaxWidth().height(320.dp).clip(MaterialTheme.shapes.large)) {
        LiveSafetyMap(
          points = mapPoints,
          deviceLocation = state.deviceLocation?.let { LatLng(it.latitude, it.longitude) },
          onPointClick = { id -> state.filteredReports.firstOrNull { it.id == id }?.let { viewModel.selectReport(it) } },
          onMapLongPress = viewModel::openReportDialog,
          modifier = Modifier.fillMaxSize().testTag("canvas_hazard_map"),
          cameraAction = state.cameraAction
        )
        Surface(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          shape = MaterialTheme.shapes.medium,
          shadowElevation = 2.dp
        ) {
          Column {
            IconButton(onClick = { viewModel.zoom(1.0) }, modifier = Modifier.testTag("btn_map_zoom_in")) {
              Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
            }
            IconButton(onClick = { viewModel.zoom(-1.0) }, modifier = Modifier.testTag("btn_map_zoom_out")) {
              Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
            }
            IconButton(
              onClick = onRequestLocation,
              enabled = !state.centeringLocation,
              modifier = Modifier.testTag("btn_map_center_me")
            ) {
              Icon(Icons.Default.MyLocation, contentDescription = "My location")
            }
          }
        }
      }
    }
    item {
      Text(
        "Streets come from OpenStreetMap. Markers are time-limited hazard reports (6h–72h) with explicit verification status — no unverified AI danger scores or route predictions. Long-press a spot to add a report.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      state.locationMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
      state.nearestActiveReport?.let { report ->
        val fix = state.deviceLocation
        if (fix != null && viewModel.isFresh(fix)) {
          Text(
            "Active report nearby: ${report.title} (${viewModel.distanceLabel(fix, report)})",
            modifier = Modifier.testTag("banner_proximity_alert"),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleSmall
          )
        }
      }
    }
    state.selectedReport?.let { report ->
      item("selected_report") {
        HazardDetailsCard(
          report = report,
          nowMillis = now,
          distance = state.deviceLocation?.takeIf(viewModel::isFresh)?.let { viewModel.distanceLabel(it, report) },
          onConfirm = { viewModel.confirmReport(report.id) },
          onResolve = { viewModel.resolveReport(report.id) },
          onDirections = {
            if (!openMapDirections(context, report.latitude, report.longitude, report.title)) {
              scope.launch { snackbar.showSnackbar("No map or browser app is available.") }
            }
          },
          onCall = {
            if (!openDialer(context, report.nearestPoliceContact)) {
              scope.launch { snackbar.showSnackbar("No dialer app is available.") }
            }
          }
        )
      }
    }
    item {
      Text("Active hazard reports (${state.filteredReports.size})", style = MaterialTheme.typography.titleMedium)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
          FilterChip(
            selected = state.selectedVerificationFilter == null && state.selectedCategoryFilter == null,
            onClick = {
              viewModel.setVerificationFilter(null)
              viewModel.setCategoryFilter(null)
            },
            label = { Text("All active") }
          )
        }
        items(HazardVerificationStatus.entries) { status ->
          FilterChip(
            selected = state.selectedVerificationFilter == status,
            onClick = { viewModel.setVerificationFilter(status) },
            label = { Text(status.labelEn) }
          )
        }
        items(HazardCategory.entries) { category ->
          FilterChip(
            selected = state.selectedCategoryFilter == category,
            onClick = { viewModel.setCategoryFilter(category) },
            label = { Text(category.labelEn) }
          )
        }
      }
    }
    if (state.filteredReports.isEmpty()) {
      item {
        Text(
          "No active hazard reports match these filters. Long-press the map or tap + to log a time-limited street observation.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
    items(state.filteredReports, key = { it.id }) { report ->
      OutlinedCard(
        onClick = { viewModel.selectReport(report, recenter = true) },
        modifier = Modifier.fillMaxWidth().testTag("item_hazard_report_${report.id}")
      ) {
        ListItem(
          headlineContent = { Text(report.title) },
          supportingContent = {
            Text("${report.verificationStatus.labelEn} · ${report.category.labelEn} · Expires in ${report.remainingHours(now)}h")
          }
        )
      }
    }
  }

  if (state.duplicateMatch != null) {
    val duplicate = state.duplicateMatch
    AlertDialog(
      onDismissRequest = viewModel::dismissDuplicateWarning,
      modifier = Modifier.testTag("dialog_duplicate_hazard_warning"),
      title = { Text("Similar nearby report found") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("A similar active hazard report already exists nearby. Confirming it adds corroboration instead of creating a duplicate.")
          Text(duplicate.existingReport.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
          Text("${duplicate.existingReport.category.labelEn} · ${duplicate.existingReport.verificationStatus.labelEn} · confirmations: ${duplicate.existingReport.confirmationsCount}")
          Text(duplicate.reason, style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = {
        Button(
          onClick = { viewModel.confirmDuplicateExisting(duplicate.existingReport.id) },
          modifier = Modifier.testTag("btn_confirm_existing_hazard")
        ) { Text("Confirm existing (+1)") }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(
            onClick = viewModel::submitDuplicateAnyway,
            modifier = Modifier.testTag("btn_submit_duplicate_anyway")
          ) { Text("Submit anyway") }
          TextButton(onClick = viewModel::dismissDuplicateWarning) { Text("Cancel") }
        }
      }
    )
  } else {
    state.reportPoint?.let { coordinates ->
      val draftSeed = pendingDraft
      var title by rememberSaveable(coordinates, draftSeed?.suggestedTitle) {
        mutableStateOf(draftSeed?.suggestedTitle.orEmpty())
      }
      var area by rememberSaveable(coordinates, draftSeed?.suggestedArea) {
        mutableStateOf(draftSeed?.suggestedArea.orEmpty())
      }
      var observation by rememberSaveable(coordinates, draftSeed?.suggestedObservation) {
        mutableStateOf(draftSeed?.suggestedObservation.orEmpty())
      }
      var category by rememberSaveable(coordinates, draftSeed?.detectedCategory) {
        mutableStateOf(draftSeed?.detectedCategory ?: HazardCategory.POOR_LIGHTING)
      }
      var ttlHours by rememberSaveable(coordinates, draftSeed?.suggestedTtlHours) {
        mutableIntStateOf(draftSeed?.suggestedTtlHours ?: 24)
      }

      AlertDialog(
        onDismissRequest = {
          if (state.reportSubmissionSuccess) HazardDraftBridge.clear()
          viewModel.closeReportDialog()
        },
        modifier = Modifier.testTag("dialog_report_hazard"),
        title = { Text(if (state.reportSubmissionSuccess) "Report saved" else "Report time-limited hazard") },
        text = {
          if (state.reportSubmissionSuccess) {
            Text(
              state.duplicateActionMessage
                ?: "Your observation is stored on this device and expires automatically after $ttlHours hours."
            )
          } else {
            Column(
              modifier = Modifier.verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                "Reports start as single-source unverified observations and expire automatically.",
                style = MaterialTheme.typography.bodySmall
              )
              OutlinedTextField(
                title, { title = it },
                label = { Text("Spot name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_hazard_title")
              )
              OutlinedTextField(
                area, { area = it },
                label = { Text("Area or landmark") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_hazard_area")
              )
              OutlinedTextField(
                observation, { observation = it },
                label = { Text("Factual observation") },
                modifier = Modifier.fillMaxWidth().testTag("input_hazard_observation")
              )
              Text("Category", style = MaterialTheme.typography.labelMedium)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(HazardCategory.entries) { item ->
                  FilterChip(
                    selected = category == item,
                    onClick = { category = item },
                    label = { Text(item.labelEn) },
                    modifier = Modifier.testTag("chip_report_category_${item.name.lowercase()}")
                  )
                }
              }
              Text("Expires after", style = MaterialTheme.typography.labelMedium)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(6, 24, 72).forEach { hours ->
                  FilterChip(
                    selected = ttlHours == hours,
                    onClick = { ttlHours = hours },
                    label = { Text("${hours}h") }
                  )
                }
              }
              state.reportError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
          }
        },
        confirmButton = {
          if (state.reportSubmissionSuccess) {
            Button(
              onClick = {
                HazardDraftBridge.clear()
                viewModel.closeReportDialog()
              },
              modifier = Modifier.testTag("btn_hazard_done")
            ) { Text("Done") }
          } else {
            Button(
              onClick = { viewModel.submitHazardReport(title, area, observation, category, ttlHours) },
              enabled = !state.savingReport && title.isNotBlank() && observation.isNotBlank(),
              modifier = Modifier.testTag("btn_hazard_save")
            ) { Text(if (state.savingReport) "Saving…" else "Save report") }
          }
        },
        dismissButton = {
          if (!state.reportSubmissionSuccess) {
            TextButton(onClick = viewModel::closeReportDialog, enabled = !state.savingReport) { Text("Cancel") }
          }
        }
      )
    }
  }
}

@Composable
private fun HazardDetailsCard(
  report: HazardReport,
  nowMillis: Long,
  distance: String?,
  onConfirm: () -> Unit,
  onResolve: () -> Unit,
  onDirections: () -> Unit,
  onCall: () -> Unit
) {
  OutlinedCard(modifier = Modifier.fillMaxWidth().testTag("card_selected_hazard_report")) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        "${report.verificationStatus.labelEn} · ${report.category.labelEn}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
      )
      Text(report.title, style = MaterialTheme.typography.titleMedium)
      if (report.areaName.isNotBlank()) Text(report.areaName)
      distance?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
      Text(report.observation, style = MaterialTheme.typography.bodyMedium)
      // The line shortens as the report ages; dashes mean nobody else has confirmed it.
      val lifetime = (report.expiresAtMillis - report.reportedAtMillis).coerceAtLeast(1L)
      StatusLine(
        if (report.verificationStatus == HazardVerificationStatus.COMMUNITY_CONFIRMED) LinkState.Sent else LinkState.Waiting,
        color = Ramisa.signals.attention,
        progress = ((report.expiresAtMillis - nowMillis).toFloat() / lifetime).coerceIn(0f, 1f)
      )
      Text(
        "Confirmations: ${report.confirmationsCount} · Auto-expires in ${report.remainingHours(nowMillis)}h",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onConfirm, modifier = Modifier.testTag("btn_confirm_hazard_report")) {
          Icon(Icons.Default.CheckCircle, contentDescription = null)
          Text("Confirm (+1)", modifier = Modifier.padding(start = 4.dp))
        }
        TextButton(onClick = onResolve, modifier = Modifier.testTag("btn_resolve_hazard_report")) {
          Icon(Icons.Default.DeleteOutline, contentDescription = null)
          Text("Clear", modifier = Modifier.padding(start = 4.dp))
        }
        TextButton(onClick = onDirections, modifier = Modifier.testTag("btn_directions_hazard")) {
          Icon(Icons.Default.Directions, contentDescription = null)
          Text("Directions", modifier = Modifier.padding(start = 4.dp))
        }
      }
      if (report.nearestPoliceContact.isNotBlank()) {
        TextButton(onClick = onCall, modifier = Modifier.testTag("btn_call_police_hazard")) {
          Icon(Icons.Default.Call, contentDescription = null)
          Text("Station contact", modifier = Modifier.padding(start = 4.dp))
        }
      }
    }
  }
}

private fun HazardVerificationStatus.pinColor(): String = when (this) {
  HazardVerificationStatus.COMMUNITY_CONFIRMED -> "#B91C1C"
  HazardVerificationStatus.UNVERIFIED_REPORT -> "#D97706"
}

internal fun openMapDirections(context: Context, latitude: Double, longitude: Double, name: String): Boolean {
  val point = "$latitude,$longitude"
  val map = Uri.parse("geo:$point?q=" + Uri.encode("$point ($name)"))
  val directions = Uri.parse("https://www.google.com/maps/dir/")
    .buildUpon().appendQueryParameter("api", "1").appendQueryParameter("destination", point).build()
  return launchViewIntent(context, Intent(Intent.ACTION_VIEW, map)) ||
    launchViewIntent(context, Intent(Intent.ACTION_VIEW, directions))
}

internal fun openDialer(context: Context, phone: String): Boolean =
  launchViewIntent(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))

private fun launchViewIntent(context: Context, intent: Intent): Boolean = try {
  context.startActivity(intent)
  true
} catch (_: ActivityNotFoundException) {
  false
} catch (_: SecurityException) {
  false
}
