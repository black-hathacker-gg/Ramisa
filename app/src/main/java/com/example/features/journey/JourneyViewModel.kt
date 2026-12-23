package com.example.features.journey

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.RamisaSafetyEngine
import com.example.core.location.EmergencyLocationManager
import com.example.core.sms.EmergencySmsDispatcher
import com.example.data.repository.JourneyRepositoryImpl
import com.example.domain.model.Journey
import com.example.domain.model.JourneyStatus
import com.example.domain.model.TravelMode
import com.example.domain.repository.JourneyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JourneyUiState(
  val startLocation: String = "",
  val destination: String = "",
  val expectedDurationMinutes: Int = 30,
  val travelMode: TravelMode = TravelMode.RICKSHAW,
  val vehiclePlateNumber: String = "",
  val driverInfo: String = "",
  val notes: String = "",
  val activeJourney: Journey? = null,
  val isJourneyActive: Boolean = false,
  val elapsedMinutes: Int = 0,
  val elapsedSeconds: Int = 0,
  val isSafetyPromptVisible: Boolean = false,
  val promptCountdownSeconds: Int = 30,
  val isDeviationAlertTriggered: Boolean = false,
  val isLiveSharingEnabled: Boolean = false,
  val isRefreshingLiveLocation: Boolean = false,
  val liveShareUpdatedAtMillis: Long? = null,
  val liveShareMessage: String = "",
  val locationUpdatedAtMillis: Long? = null,
  val statusMessage: String? = null
)

class JourneyViewModel(
  application: Application
) : AndroidViewModel(application) {

  private val journeyRepository: JourneyRepository = JourneyRepositoryImpl.shared

  private val _uiState = MutableStateFlow(JourneyUiState())
  val uiState: StateFlow<JourneyUiState> = _uiState.asStateFlow()

  private var timerJob: Job? = null
  private var promptCountdownJob: Job? = null
  private var arrivalCheckShown = false

  init {
    viewModelScope.launch {
      journeyRepository.activeJourney.collect { journey ->
        _uiState.update {
          it.copy(
            activeJourney = journey,
            isJourneyActive = journey != null && journey.status == JourneyStatus.IN_PROGRESS
          )
        }
      }
    }

    viewModelScope.launch {
      EmergencyLocationManager.latestLocation.collect { loc ->
        if (loc?.isAvailable == true) {
          if (_uiState.value.isJourneyActive) journeyRepository.updateLocation(loc)
          _uiState.update { state ->
            val next = if (state.startLocation.isBlank()) state.copy(startLocation = loc.description()) else state
            if (next.isLiveSharingEnabled) {
              next.copy(
                locationUpdatedAtMillis = System.currentTimeMillis(),
                liveShareMessage = buildLiveShareMessageFor(loc, next),
                liveShareUpdatedAtMillis = System.currentTimeMillis()
              )
            } else {
              next.copy(locationUpdatedAtMillis = System.currentTimeMillis())
            }
          }
        }
      }
    }
  }

  fun useCurrentGpsLocation() {
    viewModelScope.launch {
      val loc = EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
      _uiState.update {
        if (loc.isAvailable) it.copy(startLocation = loc.description(), statusMessage = null)
        else it.copy(statusMessage = "Location unavailable. Enter your starting point or enable device location.")
      }
    }
  }

  fun onStartLocationChanged(loc: String) = _uiState.update { it.copy(startLocation = loc) }
  fun onDestinationChanged(dest: String) = _uiState.update { it.copy(destination = dest) }
  fun onDurationChanged(minutes: Int) = _uiState.update { it.copy(expectedDurationMinutes = minutes.coerceIn(5, 180)) }
  fun onTravelModeSelected(mode: TravelMode) = _uiState.update { it.copy(travelMode = mode) }
  fun onVehiclePlateChanged(plate: String) = _uiState.update { it.copy(vehiclePlateNumber = plate) }
  fun onDriverInfoChanged(driver: String) = _uiState.update { it.copy(driverInfo = driver) }
  fun onNotesChanged(notes: String) = _uiState.update { it.copy(notes = notes) }

  fun startJourney() {
    if (_uiState.value.isJourneyActive) return
    val state = _uiState.value
    if (state.startLocation.isBlank() || state.destination.isBlank()) {
      _uiState.update { it.copy(statusMessage = "Enter a starting point and destination.") }
      return
    }
    viewModelScope.launch {
      val res = journeyRepository.startJourney(
        startLocation = state.startLocation,
        destination = state.destination,
        expectedArrivalMinutes = state.expectedDurationMinutes,
        travelMode = state.travelMode,
        notes = state.notes,
        vehiclePlateNumber = state.vehiclePlateNumber,
        driverInfo = state.driverInfo
      )
      if (res.isSuccess) {
        _uiState.update {
          it.copy(
            elapsedMinutes = 0,
            elapsedSeconds = 0,
            isSafetyPromptVisible = false,
            isDeviationAlertTriggered = false,
            statusMessage = "Journey monitoring started on this device. You can share ride details anytime and will be prompted to check in at ETA."
          )
        }
        startTrackingTimer()
      }
    }
  }

  private fun startTrackingTimer() {
    timerJob?.cancel()
    val startedAt = SystemClock.elapsedRealtime()
    arrivalCheckShown = false
    timerJob = viewModelScope.launch {
      while (true) {
        delay(1000)
        val elapsedSeconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000L).toInt()
        _uiState.update { current ->
          current.copy(elapsedSeconds = elapsedSeconds, elapsedMinutes = elapsedSeconds / 60)
        }
        if (!arrivalCheckShown && _uiState.value.elapsedMinutes >= _uiState.value.expectedDurationMinutes) {
          arrivalCheckShown = true
          triggerSafetyCheckPrompt(true)
        }
      }
    }
  }

  fun toggleLiveLocationSharing(enabled: Boolean) {
    _uiState.update { state ->
      if (!enabled) {
        state.copy(
          isLiveSharingEnabled = false,
          liveShareMessage = "",
          liveShareUpdatedAtMillis = null,
          statusMessage = "Live location sharing stopped. No location was sent automatically."
        )
      } else {
        val location = currentShareLocation()
        val message = buildLiveShareMessageFor(location, state)
        state.copy(
          isLiveSharingEnabled = true,
          liveShareMessage = message,
          liveShareUpdatedAtMillis = System.currentTimeMillis(),
          statusMessage = if (location?.isAvailable == true) {
            "Live share message ready. Tap Share live location to send it yourself."
          } else {
            "Live sharing is on, but location is unavailable. Enable GPS and refresh before sharing."
          }
        )
      }
    }
  }

  fun refreshLiveLocationShare() {
    if (_uiState.value.isRefreshingLiveLocation) return
    _uiState.update { it.copy(isRefreshingLiveLocation = true, statusMessage = "Refreshing device GPS location…") }
    viewModelScope.launch(Dispatchers.IO) {
      val freshLocation = runCatching {
        withTimeoutOrNull(7_000L) {
          EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
        }
      }.getOrNull()?.takeIf { it.isAvailable }
      val location = freshLocation ?: currentShareLocation()
      val now = System.currentTimeMillis()
      _uiState.update { state ->
        state.copy(
          isRefreshingLiveLocation = false,
          liveShareMessage = buildLiveShareMessageFor(location, state),
          liveShareUpdatedAtMillis = now,
          locationUpdatedAtMillis = if (location?.isAvailable == true) now else state.locationUpdatedAtMillis,
          statusMessage = when {
            state.isLiveSharingEnabled && location?.isAvailable == true ->
              "Live share message refreshed. Sharing still requires your tap."
            state.isLiveSharingEnabled ->
              "Location unavailable. Allow GPS permission or move to an open area and retry."
            location?.isAvailable == true ->
              "Preview refreshed. Turn on live sharing or tap Share to send manually."
            else ->
              "GPS unavailable right now. Turn on location permission and retry."
          }
        )
      }
    }
  }

  fun buildLiveShareText(): String {
    val state = _uiState.value
    val location = currentShareLocation()
    return buildLiveShareMessageFor(location, state)
  }

  private fun currentShareLocation(): com.example.domain.model.GeoLocation? {
    val activeLocation = _uiState.value.activeJourney?.lastLocation?.takeIf { it.isAvailable }
    return activeLocation ?: EmergencyLocationManager.latestLocation.value?.takeIf { it.isAvailable }
  }

  private fun buildLiveShareMessageFor(
    location: com.example.domain.model.GeoLocation?,
    state: JourneyUiState
  ): String {
    val active = state.activeJourney
    val mode = active?.travelMode ?: state.travelMode
    val start = active?.startLocation ?: state.startLocation
    val dest = active?.destination ?: state.destination
    val trip = if (start.isNotBlank() || dest.isNotBlank()) {
      "${start.ifBlank { "Current location" }} -> ${dest.ifBlank { "Destination not set" }} (${mode.labelEn})"
    } else ""
    return RamisaSafetyEngine.buildLiveLocationShareMessage(
      location = location,
      journeySummary = trip,
      message = "Manual consent-based share from RAMISA journey monitor"
    )
  }

  fun buildShareTripText(): String = buildString {
    val active = _uiState.value.activeJourney
    val mode = active?.travelMode ?: _uiState.value.travelMode
    val start = active?.startLocation ?: _uiState.value.startLocation
    val dest = active?.destination ?: _uiState.value.destination
    val plate = (active?.vehiclePlateNumber ?: _uiState.value.vehiclePlateNumber).trim()
    val driver = (active?.driverInfo ?: _uiState.value.driverInfo).trim()
    val eta = active?.expectedArrivalMinutes ?: _uiState.value.expectedDurationMinutes

    appendLine("RAMISA Journey & Ride Check-in (${mode.labelEn})")
    if (start.isNotBlank()) appendLine("From: $start")
    if (dest.isNotBlank()) appendLine("To: $dest")
    if (plate.isNotBlank()) appendLine("Vehicle / Plate: $plate")
    if (driver.isNotBlank()) appendLine("Driver / Notes: $driver")
    appendLine("Expected duration: $eta minutes")
    val loc = active?.lastLocation?.takeIf { it.isAvailable }
      ?: EmergencyLocationManager.latestLocation.value?.takeIf { it.isAvailable }
    if (loc != null) {
      appendLine("Last recorded location: https://www.google.com/maps?q=${loc.latitude},${loc.longitude}")
    }
  }.trimEnd()

  fun completeJourney() {
    val journeyId = _uiState.value.activeJourney?.id ?: return
    val destination = _uiState.value.destination
    viewModelScope.launch {
      if (journeyRepository.completeJourney(journeyId).getOrNull() != true) return@launch
      timerJob?.cancel()
      promptCountdownJob?.cancel()

      val smsSent = EmergencySmsDispatcher.dispatchSafeArrivalSms(
        context = getApplication(),
        destination = destination
      )

      val confirmationMsg = if (smsSent) {
        "Arrival SMS accepted for sending. Check RAMISA for delivery status."
      } else {
        "You marked yourself safe. Journey completed."
      }

      _uiState.update {
        it.copy(
          isJourneyActive = false,
          isSafetyPromptVisible = false,
          statusMessage = confirmationMsg
        )
      }
    }
  }

  fun cancelJourney() {
    val journeyId = _uiState.value.activeJourney?.id ?: return
    viewModelScope.launch {
      journeyRepository.cancelJourney(journeyId)
      timerJob?.cancel()
      promptCountdownJob?.cancel()
      _uiState.update {
        it.copy(
          isJourneyActive = false,
          isSafetyPromptVisible = false,
          statusMessage = "Journey ended."
        )
      }
    }
  }

  fun triggerSafetyCheckPrompt(show: Boolean) {
    _uiState.update { it.copy(isSafetyPromptVisible = show, promptCountdownSeconds = 30) }
    if (show) {
      promptCountdownJob?.cancel()
      promptCountdownJob = viewModelScope.launch {
        for (i in 30 downTo 1) {
          _uiState.update { it.copy(promptCountdownSeconds = i) }
          delay(1000)
        }
        _uiState.update {
          it.copy(
            isDeviationAlertTriggered = true,
            isSafetyPromptVisible = false,
            statusMessage = "Check-in timed out. Open SOS if you need to alert your contacts."
          )
        }
      }
    } else {
      promptCountdownJob?.cancel()
    }
  }

  fun confirmSafetyCheck(safe: Boolean, onTriggerSos: (() -> Unit)? = null) {
    promptCountdownJob?.cancel()
    viewModelScope.launch {
      journeyRepository.respondToSafetyCheck(safe)
      if (safe) {
        _uiState.update {
          it.copy(
            isSafetyPromptVisible = false,
            statusMessage = "Safety check confirmed."
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isSafetyPromptVisible = false,
            isDeviationAlertTriggered = true
          )
        }
        onTriggerSos?.invoke()
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
    promptCountdownJob?.cancel()
  }
}
