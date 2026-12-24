package com.example.features.emergency

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.RamisaSafetyEngine
import com.example.core.location.EmergencyLocationManager
import com.example.core.sms.EmergencySmsDispatcher
import com.example.core.sms.SmsDispatchReport
import com.example.data.local.AppDatabase
import com.example.data.local.toDomain
import com.example.data.repository.AppSessionManager
import com.example.data.repository.EmergencyRepositoryImpl
import com.example.data.repository.JourneyRepositoryImpl
import com.example.domain.model.EmergencyContact
import com.example.domain.model.EmergencyStatus
import com.example.domain.model.GeoLocation
import com.example.domain.model.TriggerType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class EmergencyUiState(
  val status: EmergencyStatus = EmergencyStatus.IDLE,
  val triggerType: TriggerType = TriggerType.SOS_BUTTON,
  val emergencyEventId: String = "",
  val elapsedSeconds: Int = 0,
  val location: GeoLocation = GeoLocation(),
  val locationLabel: String = "Location unavailable",
  val contactsNotifiedCount: Int = 0,
  val contactedNames: List<String> = emptyList(),
  val isSmsFallbackQueued: Boolean = false,
  val enteredPin: String = "",
  val pinErrorMessage: String? = null,
  val isResolveDialogVisible: Boolean = false,
  val isSmsSent: Boolean = false,
  val isSmsPermissionGranted: Boolean = false,
  val smsStatusSummary: String = "No emergency SMS has been sent from this screen.",
  val emergencyContacts: List<EmergencyContact> = emptyList(),
  val primaryContact: EmergencyContact? = null,
  val isLiveLocationStreaming: Boolean = false,
  val nationalHotlineCallState: String? = null,
  val isDispatching: Boolean = false,
  val deliveredCount: Int = 0,
  val unknownCount: Int = 0,
  val lastReport: SmsDispatchReport? = null,
  val hasSafetyPin: Boolean = false,
  val selectedSituation: RamisaSafetyEngine.IncidentSituation? = null,
  val incidentNoteDraft: String = "",
  val incidentSummary: RamisaSafetyEngine.IncidentSummaryResult =
    RamisaSafetyEngine.classifyAndSummarizeIncident(RamisaSafetyEngine.IncidentContextInput())
)

class EmergencyViewModel(application: Application) : AndroidViewModel(application) {
  private val emergencyRepository = EmergencyRepositoryImpl.shared
  private val db = AppDatabase.getDatabase(application)
  private val _uiState = MutableStateFlow(EmergencyUiState())
  val uiState = _uiState.asStateFlow()
  private var timerJob: Job? = null
  private var dispatchJob: Job? = null

  init {
    refreshPermissions()
    viewModelScope.launch {
      AppSessionManager.currentUser.collect { user ->
        val pinPresent = !user?.emergencyPin.isNullOrBlank() || runCatching {
          !db.userDao().getProfileSync()?.emergencyPin.isNullOrBlank()
        }.getOrDefault(false)
        _uiState.update { it.copy(hasSafetyPin = pinPresent) }
      }
    }
    viewModelScope.launch {
      db.emergencyContactDao().getAllContacts().collect { list ->
        _uiState.update { it.copy(emergencyContacts = list, primaryContact = list.firstOrNull { contact -> contact.callEnabled }) }
      }
    }
    viewModelScope.launch {
      EmergencySmsDispatcher.reports.collect { reports ->
        reports[_uiState.value.emergencyEventId]?.let(::applyReport)
      }
    }
    viewModelScope.launch {
      EmergencyLocationManager.latestLocation.collect { location ->
        if (location != null) _uiState.update { state ->
          val updated = state.copy(location = location,
            locationLabel = location.description(), isLiveLocationStreaming = false)
          updated.copy(incidentSummary = buildSummary(updated))
        }
      }
    }
  }

  fun selectIncidentSituation(situation: RamisaSafetyEngine.IncidentSituation?) {
    _uiState.update { state ->
      val toggled = if (state.selectedSituation == situation) null else situation
      val next = state.copy(selectedSituation = toggled)
      next.copy(incidentSummary = buildSummary(next))
    }
  }

  fun updateIncidentNoteDraft(note: String) {
    _uiState.update { state ->
      val next = state.copy(incidentNoteDraft = note)
      next.copy(incidentSummary = buildSummary(next))
    }
  }

  private fun buildSummary(state: EmergencyUiState): RamisaSafetyEngine.IncidentSummaryResult {
    val activeTrip = JourneyRepositoryImpl.shared.activeJourney.value?.let { trip ->
      val plate = trip.vehiclePlateNumber.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
      "${trip.startLocation} -> ${trip.destination}$plate"
    }
    return RamisaSafetyEngine.classifyAndSummarizeIncident(
      RamisaSafetyEngine.IncidentContextInput(
        triggerType = state.triggerType,
        selectedSituation = state.selectedSituation,
        userNote = state.incidentNoteDraft,
        location = state.location.takeIf { it.isAvailable },
        activeJourneySummary = activeTrip
      )
    )
  }

  fun refreshPermissions() {
    val granted = ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
    _uiState.update { it.copy(isSmsPermissionGranted = granted) }
  }

  fun refreshLocation() {
    viewModelScope.launch {
      _uiState.update { it.copy(locationLabel = "Requesting device location…") }
      val location = withTimeoutOrNull(7_000L) {
        EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
      } ?: GeoLocation()
      _uiState.update { it.copy(location = location, locationLabel = location.description()) }
    }
  }

  /** Legacy name retained for callers. No automatic call is made regardless of initiateCall. */
  @Suppress("UNUSED_PARAMETER")
  fun dispatchSimSmsAndCall(customNote: String = "", initiateCall: Boolean = false) {
    triggerSos(note = customNote, autoCall = false)
  }

  /** Call only after an explicit user confirmation or a previously configured safety trigger. */
  @Suppress("UNUSED_PARAMETER")
  fun triggerSos(triggerType: TriggerType = TriggerType.SOS_BUTTON, note: String = "", autoCall: Boolean = false) {
    if (dispatchJob?.isActive == true || _uiState.value.isSmsFallbackQueued) return
    dispatchJob = viewModelScope.launch {
      refreshPermissions()
      _uiState.update { it.copy(isDispatching = true, isSmsSent = false, contactsNotifiedCount = 0,
        contactedNames = emptyList(), deliveredCount = 0, unknownCount = 0, lastReport = null,
        smsStatusSummary = "Preparing your confirmed SMS request…") }
      try {
        val event = emergencyRepository.triggerSos(_uiState.value.location.takeIf { it.isAvailable }, triggerType, note).getOrThrow()
        _uiState.update { state ->
          val next = state.copy(
            status = EmergencyStatus.SOS_ACTIVE,
            triggerType = triggerType,
            emergencyEventId = event.id,
            elapsedSeconds = 0,
            pinErrorMessage = null
          )
          next.copy(incidentSummary = buildSummary(next))
        }
        startEmergencyTimer()
        val report = EmergencySmsDispatcher.dispatchEmergencySms(getApplication(), customNote = note,
          location = _uiState.value.location.takeIf { it.isAvailable }, eventId = event.id)
        applyReport(report)
      } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) {
        _uiState.update { it.copy(smsStatusSummary = "SMS outcome could not be verified. No automatic retry will be made.", unknownCount = 1) }
      } finally { _uiState.update { it.copy(isDispatching = false) } }
    }
  }

  private fun applyReport(report: SmsDispatchReport) {
    emergencyRepository.recordSmsConfirmation(report.eventId, report.successCount)
    _uiState.update { current -> current.copy(
      contactsNotifiedCount = report.successCount, contactedNames = report.successfulContactNames,
      isSmsFallbackQueued = report.pendingCount > 0, isSmsSent = report.successCount > 0,
      isSmsPermissionGranted = report.isPermissionGranted, smsStatusSummary = report.statusSummary,
      deliveredCount = report.deliveredCount, unknownCount = report.unknownCount, lastReport = report,
      location = report.locationUsed ?: current.location,
      locationLabel = report.locationUsed?.description() ?: current.locationLabel,
      status = if (current.status == EmergencyStatus.RESOLVED) current.status else if (report.successCount > 0)
        EmergencyStatus.CONTACTS_NOTIFIED else EmergencyStatus.SOS_ACTIVE
    ) }
  }

  private fun startEmergencyTimer() {
    timerJob?.cancel()
    timerJob = viewModelScope.launch { while (true) { delay(1_000L)
      _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
    } }
  }
  fun showResolveDialog(show: Boolean) {
    _uiState.update { it.copy(isResolveDialogVisible = show, enteredPin = "", pinErrorMessage = null) }
    if (show) {
      viewModelScope.launch {
        val hasPin = resolveConfiguredPin().isNotBlank()
        _uiState.update { it.copy(hasSafetyPin = hasPin) }
      }
    }
  }
  fun onPinEntered(pin: String) { _uiState.update { it.copy(enteredPin = pin, pinErrorMessage = null) } }
  fun resolveEmergency(onResolved: () -> Unit) {
    viewModelScope.launch {
      val pin = resolveConfiguredPin()
      _uiState.update { it.copy(hasSafetyPin = pin.isNotBlank()) }
      val result = if (pin.isBlank()) {
        emergencyRepository.resolveEmergencyWithoutPin(_uiState.value.emergencyEventId)
      } else {
        emergencyRepository.resolveEmergency(_uiState.value.emergencyEventId, _uiState.value.enteredPin, pin)
      }
      if (result.isSuccess) {
        timerJob?.cancel()
        dispatchJob?.cancel()
        _uiState.update { current ->
          val reset = current.copy(
            status = EmergencyStatus.IDLE,
            emergencyEventId = "",
            elapsedSeconds = 0,
            contactsNotifiedCount = 0,
            contactedNames = emptyList(),
            isSmsFallbackQueued = false,
            enteredPin = "",
            pinErrorMessage = null,
            isResolveDialogVisible = false,
            isSmsSent = false,
            smsStatusSummary = "No emergency SMS has been sent from this screen.",
            isDispatching = false,
            deliveredCount = 0,
            unknownCount = 0,
            lastReport = null
          )
          reset.copy(incidentSummary = buildSummary(reset))
        }
        onResolved()
      } else _uiState.update { it.copy(pinErrorMessage = result.exceptionOrNull()?.message ?: "Invalid safety PIN") }
    }
  }

  private suspend fun resolveConfiguredPin(): String = try {
    db.userDao().getProfileSync()?.toDomain()?.emergencyPin?.takeIf { it.isNotBlank() }
  } catch (_: Exception) {
    null
  } ?: AppSessionManager.currentUser.value?.emergencyPin.orEmpty()
  override fun onCleared() { timerJob?.cancel(); super.onCleared() }
}
