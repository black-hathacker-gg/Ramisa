package com.example.features.map

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.location.EmergencyLocationManager
import com.example.data.repository.HazardReportsRepositoryImpl
import com.example.domain.model.GeoLocation
import com.example.domain.model.HazardCategory
import com.example.domain.model.HazardReport
import com.example.domain.model.HazardVerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng
import kotlin.math.roundToInt

data class DangerMapUiState(
  val deviceLocation: GeoLocation? = null,
  val locationMessage: String? = null,
  val centeringLocation: Boolean = false,
  val selectedReport: HazardReport? = null,
  val searchQuery: String = "",
  val selectedVerificationFilter: HazardVerificationStatus? = null,
  val selectedCategoryFilter: HazardCategory? = null,
  val allReports: List<HazardReport> = emptyList(),
  val filteredReports: List<HazardReport> = emptyList(),
  val nearestActiveReport: HazardReport? = null,
  val reportPoint: LatLng? = null,
  val reportSubmissionSuccess: Boolean = false,
  val duplicateActionMessage: String? = null,
  val reportError: String? = null,
  val savingReport: Boolean = false,
  val duplicateMatch: com.example.core.ai.RamisaSafetyEngine.DuplicateHazardMatch? = null,
  val cameraAction: Pair<Long, MapCameraAction>? = null
)

class DangerMapViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = HazardReportsRepositoryImpl(application)
  private val _uiState = MutableStateFlow(DangerMapUiState())
  val uiState: StateFlow<DangerMapUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch(Dispatchers.IO) { repository.loadLocalReports() }
    viewModelScope.launch {
      repository.hazardReports.collect { reports ->
        update { it.copy(allReports = reports) }
      }
    }
    viewModelScope.launch {
      EmergencyLocationManager.latestLocation.collect { location ->
        if (EmergencyLocationManager.hasLocationPermission(application)) {
          update { it.copy(deviceLocation = location?.takeIf(GeoLocation::isAvailable)) }
        }
      }
    }
  }

  fun refreshLocation(recenter: Boolean = true) {
    if (_uiState.value.centeringLocation) return
    update { it.copy(centeringLocation = true, locationMessage = null) }
    viewModelScope.launch {
      val location = EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
      update { state ->
        if (location.isAvailable) {
          state.copy(
            deviceLocation = location,
            centeringLocation = false,
            locationMessage = if (isFresh(location)) null else "Showing your last known location.",
            cameraAction = if (recenter) cameraAction(MapCameraAction.Center(LatLng(location.latitude, location.longitude), 13.0))
              else state.cameraAction
          )
        } else {
          state.copy(deviceLocation = null, centeringLocation = false, locationMessage = location.addressName)
        }
      }
    }
  }

  fun locationDenied() {
    update { it.copy(deviceLocation = null, locationMessage = "Enable location permission to see where you are.") }
  }

  fun selectReport(report: HazardReport, recenter: Boolean = false) {
    update {
      it.copy(
        selectedReport = report,
        cameraAction = if (recenter) cameraAction(MapCameraAction.Center(LatLng(report.latitude, report.longitude), 13.5))
          else it.cameraAction
      )
    }
  }

  fun setSearchQuery(query: String) = update { it.copy(searchQuery = query) }

  fun setVerificationFilter(status: HazardVerificationStatus?) =
    update { it.copy(selectedVerificationFilter = status.takeUnless { value -> value == it.selectedVerificationFilter }) }

  fun setCategoryFilter(category: HazardCategory?) =
    update { it.copy(selectedCategoryFilter = category.takeUnless { value -> value == it.selectedCategoryFilter }) }

  fun zoom(steps: Double) = update { it.copy(cameraAction = cameraAction(MapCameraAction.Zoom(steps))) }

  fun openReportDialog(point: LatLng) =
    update { it.copy(reportPoint = point, reportSubmissionSuccess = false, duplicateActionMessage = null, reportError = null, duplicateMatch = null) }

  fun closeReportDialog() {
    if (!_uiState.value.savingReport) update { it.copy(reportPoint = null, duplicateMatch = null, duplicateActionMessage = null) }
  }

  fun dismissDuplicateWarning() {
    update { it.copy(duplicateMatch = null) }
  }

  private var pendingSubmission: PendingHazardSubmission? = null

  private data class PendingHazardSubmission(
    val title: String,
    val areaName: String,
    val observation: String,
    val category: HazardCategory,
    val ttlHours: Int,
    val lat: Double,
    val lng: Double
  )

  fun submitHazardReport(
    title: String,
    areaName: String,
    observation: String,
    category: HazardCategory,
    ttlHours: Int
  ) {
    val state = _uiState.value
    val point = state.reportPoint ?: return
    if (state.savingReport || title.isBlank() || observation.isBlank()) return
    val submission = PendingHazardSubmission(
      title = title.trim(),
      areaName = areaName.trim(),
      observation = observation.trim(),
      category = category,
      ttlHours = ttlHours,
      lat = point.latitude,
      lng = point.longitude
    )
    update { it.copy(savingReport = true, reportError = null, duplicateMatch = null, duplicateActionMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      val duplicate = repository.findDuplicateHazardReport(
        title = submission.title,
        areaName = submission.areaName,
        observation = submission.observation,
        category = submission.category,
        lat = submission.lat,
        lng = submission.lng
      )
      if (duplicate != null) {
        pendingSubmission = submission
        update { it.copy(savingReport = false, duplicateMatch = duplicate) }
        return@launch
      }
      saveSubmission(submission)
    }
  }

  fun confirmDuplicateExisting(reportId: String) {
    val pending = pendingSubmission
    viewModelScope.launch(Dispatchers.IO) {
      val confirmed = repository.confirmHazardReport(reportId)
      pendingSubmission = null
      update {
        it.copy(
          savingReport = false,
          duplicateMatch = null,
          reportError = if (confirmed) null else "Couldn’t confirm the existing report.",
          reportSubmissionSuccess = confirmed,
          duplicateActionMessage = if (confirmed) {
            "Existing nearby report confirmed (+1). No duplicate report was created."
          } else null,
          selectedReport = if (confirmed) it.selectedReport?.takeIf { r -> r.id == reportId } ?: it.allReports.firstOrNull { r -> r.id == reportId } else it.selectedReport
        )
      }
    }
  }

  fun submitDuplicateAnyway() {
    val pending = pendingSubmission ?: return
    pendingSubmission = null
    update { it.copy(duplicateMatch = null, savingReport = true, reportError = null) }
    viewModelScope.launch(Dispatchers.IO) { saveSubmission(pending) }
  }

  private suspend fun saveSubmission(submission: PendingHazardSubmission) {
    val success = repository.submitHazardReport(
      title = submission.title,
      areaName = submission.areaName,
      observation = submission.observation,
      category = submission.category,
      ttlHours = submission.ttlHours,
      lat = submission.lat,
      lng = submission.lng
    )
    update {
      it.copy(
        savingReport = false,
        reportSubmissionSuccess = success,
        duplicateActionMessage = if (success) "Your observation is stored on this device and expires automatically after ${submission.ttlHours} hours." else null,
        reportError = if (success) null else "Couldn’t save this report on your device. Try again."
      )
    }
  }

  fun confirmReport(reportId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      repository.confirmHazardReport(reportId)
    }
  }

  fun resolveReport(reportId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      repository.resolveHazardReport(reportId)
    }
  }

  private fun update(change: (DangerMapUiState) -> DangerMapUiState) {
    val now = System.currentTimeMillis()
    _uiState.update { current ->
      val next = change(current)
      val query = next.searchQuery.trim()
      val location = next.deviceLocation?.takeIf(::isFresh)
      val activeReports = next.allReports.filter { it.isActive(now) }
      val sorted = activeReports.sortedBy { report ->
        location?.let { HazardReportsRepositoryImpl.distanceKm(it.latitude, it.longitude, report.latitude, report.longitude) } ?: 0.0
      }
      val filtered = sorted.filter { report ->
        (next.selectedVerificationFilter == null || report.verificationStatus == next.selectedVerificationFilter) &&
          (next.selectedCategoryFilter == null || report.category == next.selectedCategoryFilter) &&
          (query.isEmpty() || report.title.contains(query, true) || report.areaName.contains(query, true) ||
            report.observation.contains(query, true))
      }
      val nearby = location?.let { fix ->
        sorted.firstOrNull {
          HazardReportsRepositoryImpl.distanceKm(fix.latitude, fix.longitude, it.latitude, it.longitude) <= 1.5
        }
      }
      next.copy(
        allReports = activeReports,
        filteredReports = filtered,
        selectedReport = next.selectedReport?.let { selected -> filtered.firstOrNull { it.id == selected.id } },
        nearestActiveReport = nearby
      )
    }
  }

  private fun cameraAction(action: MapCameraAction): Pair<Long, MapCameraAction> =
    SystemClock.elapsedRealtimeNanos() to action

  internal fun isFresh(location: GeoLocation): Boolean =
    (location.locationAgeMillis ?: Long.MAX_VALUE) < 120_000L

  internal fun distanceLabel(location: GeoLocation, report: HazardReport): String {
    val km = HazardReportsRepositoryImpl.distanceKm(location.latitude, location.longitude, report.latitude, report.longitude)
    val distance = (km * 10.0).roundToInt() / 10.0
    return "$distance km away"
  }
}
