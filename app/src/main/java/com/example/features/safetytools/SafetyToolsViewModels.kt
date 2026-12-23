package com.example.features.safetytools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.RamisaSafetyEngine
import com.example.core.location.EmergencyLocationManager
import com.example.core.sensor.CrashDetectionManager
import com.example.data.local.AppDatabase
import com.example.data.local.toDomain
import com.example.data.repository.AppSessionManager
import com.example.domain.model.BreakdownAssistanceBundle
import com.example.domain.model.DisasterAlert
import com.example.domain.model.DisasterType
import com.example.domain.model.EmergencyContact
import com.example.domain.model.EvidenceBundle
import com.example.domain.model.EvidenceInput
import com.example.domain.model.EvidenceType
import com.example.domain.model.GeoLocation
import com.example.domain.model.MissingPersonAlert
import com.example.domain.model.MissingPersonDocuments
import com.example.domain.model.MultimodalHazardResult
import com.example.domain.model.TriggerType
import com.example.domain.model.UserProfile
import com.example.domain.model.VerifiedRagAnswer
import com.example.domain.model.VoiceIncidentReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Feature 2: Medical Emergency Mode
// ---------------------------------------------------------------------------

data class MedicalEmergencyModeUiState(
  val profile: UserProfile = UserProfile(),
  val emergencyContacts: List<EmergencyContact> = emptyList(),
  val card: RamisaSafetyEngine.MedicalEmergencyCard =
    RamisaSafetyEngine.buildMedicalEmergencyCard(UserProfile()),
  val isLoading: Boolean = false
)

class MedicalEmergencyModeViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(MedicalEmergencyModeUiState())
  val uiState: StateFlow<MedicalEmergencyModeUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      AppSessionManager.currentUser.collect { sessionProfile ->
        if (sessionProfile != null) {
          applyProfile(sessionProfile)
        }
      }
    }
    refreshProfile()
  }

  fun refreshProfile() {
    viewModelScope.launch {
      val sessionProfile = AppSessionManager.currentUser.value
      if (sessionProfile != null) applyProfile(sessionProfile)
      _uiState.update { it.copy(isLoading = true) }
      val loaded = runCatching {
        val db = AppDatabase.getDatabase(getApplication())
        val dbProfile = db.userDao().getProfileSync()?.toDomain()
        val contacts = db.emergencyContactDao().getAllContactsSync()
        dbProfile to contacts
      }.getOrNull()
      val resolved = sessionProfile ?: loaded?.first ?: UserProfile()
      val contacts = loaded?.second.orEmpty()
      _uiState.update {
        it.copy(
          profile = resolved,
          emergencyContacts = contacts,
          card = RamisaSafetyEngine.buildMedicalEmergencyCard(resolved, contacts),
          isLoading = false
        )
      }
    }
  }

  fun applyProfile(profile: UserProfile) {
    _uiState.update { state ->
      state.copy(
        profile = profile,
        card = RamisaSafetyEngine.buildMedicalEmergencyCard(profile, state.emergencyContacts),
        isLoading = false
      )
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 19: Offline Emergency Mode
// ---------------------------------------------------------------------------

data class OfflineEmergencyUiState(
  val isOnline: Boolean = false,
  val profile: UserProfile = UserProfile(),
  val emergencyContacts: List<EmergencyContact> = emptyList(),
  val card: RamisaSafetyEngine.MedicalEmergencyCard =
    RamisaSafetyEngine.buildMedicalEmergencyCard(UserProfile())
)

class OfflineEmergencyViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(OfflineEmergencyUiState())
  val uiState: StateFlow<OfflineEmergencyUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      AppSessionManager.currentUser.collect { sessionProfile ->
        if (sessionProfile != null) {
          _uiState.update { state ->
            state.copy(
              profile = sessionProfile,
              card = RamisaSafetyEngine.buildMedicalEmergencyCard(sessionProfile, state.emergencyContacts)
            )
          }
        }
      }
    }
    refresh()
  }

  fun refresh() {
    val online = checkNetworkAvailable()
    _uiState.update { it.copy(isOnline = online) }
    viewModelScope.launch {
      val sessionProfile = AppSessionManager.currentUser.value
      val loaded = runCatching {
        val db = AppDatabase.getDatabase(getApplication())
        val dbProfile = db.userDao().getProfileSync()?.toDomain()
        val contacts = db.emergencyContactDao().getAllContactsSync()
        dbProfile to contacts
      }.getOrNull()
      val resolved = sessionProfile ?: loaded?.first ?: UserProfile()
      val contacts = loaded?.second.orEmpty()
      _uiState.update {
        it.copy(
          isOnline = checkNetworkAvailable(),
          profile = resolved,
          emergencyContacts = contacts,
          card = RamisaSafetyEngine.buildMedicalEmergencyCard(resolved, contacts)
        )
      }
    }
  }

  private fun checkNetworkAvailable(): Boolean = runCatching {
    val cm = getApplication<Application>()
      .getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }.getOrDefault(false)
}

// ---------------------------------------------------------------------------
// Feature 3: AI Crash Detection
// ---------------------------------------------------------------------------

data class CrashDetectionUiState(
  val isMonitoring: Boolean = false,
  val hasSensors: Boolean = true,
  val latestAssessment: RamisaSafetyEngine.CrashAssessment? = null,
  val showConfirmation: Boolean = false,
  val confirmationSecondsRemaining: Int = 0,
  val sosRequested: Boolean = false,
  val statusMessage: String = "Crash detection is off. Sensors stay on this device and never trigger SOS automatically."
)

class CrashDetectionViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(CrashDetectionUiState())
  val uiState: StateFlow<CrashDetectionUiState> = _uiState.asStateFlow()

  private var confirmationJob: Job? = null
  private val manager = CrashDetectionManager(application) { assessment ->
    handleAssessment(assessment)
  }

  init {
    _uiState.update { it.copy(hasSensors = manager.hasSensors()) }
  }

  fun startMonitoring() {
    if (!manager.hasSensors()) {
      _uiState.update {
        it.copy(
          isMonitoring = false,
          hasSensors = false,
          statusMessage = "This device has no accelerometer available for local impact detection."
        )
      }
      return
    }
    val started = manager.start()
    _uiState.update {
      it.copy(
        isMonitoring = started,
        statusMessage = if (started) {
          "Monitoring motion locally. Any impact only opens a confirmation prompt — SOS is never automatic."
        } else {
          "Motion sensor could not start. No alerts are running."
        }
      )
    }
  }

  fun stopMonitoring() {
    confirmationJob?.cancel()
    confirmationJob = null
    manager.stop()
    _uiState.update {
      it.copy(
        isMonitoring = false,
        showConfirmation = false,
        confirmationSecondsRemaining = 0,
        statusMessage = "Crash detection stopped. No SOS was sent."
      )
    }
  }

  fun simulateCrash() {
    _uiState.update {
      it.copy(
        hasSensors = true,
        statusMessage = "Simulated crash candidate generated for review only."
      )
    }
    manager.simulateCrash()
  }

  private fun handleAssessment(assessment: RamisaSafetyEngine.CrashAssessment) {
    if (!assessment.isImpactDetected && !assessment.isLikelyCrash) return
    _uiState.update {
      it.copy(
        latestAssessment = assessment,
        showConfirmation = true,
        confirmationSecondsRemaining = CONFIRMATION_SECONDS,
        sosRequested = false,
        statusMessage = "Impact-like motion detected. Confirm only if you need emergency help."
      )
    }
    confirmationJob?.cancel()
    confirmationJob = viewModelScope.launch {
      repeat(CONFIRMATION_SECONDS) {
        delay(1_000L)
        _uiState.update { state ->
          state.copy(confirmationSecondsRemaining = (state.confirmationSecondsRemaining - 1).coerceAtLeast(0))
        }
      }
      // Countdown expiry only dismisses the prompt. It never opens or sends SOS.
      _uiState.update {
        it.copy(
          showConfirmation = false,
          confirmationSecondsRemaining = 0,
          statusMessage = "Crash prompt expired. No SOS was sent."
        )
      }
    }
  }

  /** Explicit user confirmation only; tests and UI call this from the confirmation button. */
  fun confirmOpenSos() {
    val assessment = _uiState.value.latestAssessment ?: return
    if (!_uiState.value.showConfirmation) return
    // latestAssessment + visible confirmation + explicit button click are required.
    confirmationJob?.cancel()
    confirmationJob = null
    manager.stop()
    _uiState.update {
      it.copy(
        isMonitoring = false,
        showConfirmation = false,
        confirmationSecondsRemaining = 0,
        sosRequested = true,
        statusMessage = "Opening SOS review after your explicit confirmation."
      )
    }
  }

  fun dismissConfirmation() {
    confirmationJob?.cancel()
    confirmationJob = null
    _uiState.update {
      it.copy(
        showConfirmation = false,
        confirmationSecondsRemaining = 0,
        statusMessage = "Crash prompt dismissed. No SOS was sent."
      )
    }
  }

  fun consumeSosRequest(): Boolean {
    if (!_uiState.value.sosRequested) return false
    _uiState.update { it.copy(sosRequested = false) }
    return true
  }

  override fun onCleared() {
    confirmationJob?.cancel()
    manager.stop()
    super.onCleared()
  }

  companion object {
    const val CONFIRMATION_SECONDS = 15
  }
}

// ---------------------------------------------------------------------------
// Feature 4: Fire & Disaster Alerts
// ---------------------------------------------------------------------------

data class DisasterAlertsUiState(
  val alerts: List<DisasterAlert> = emptyList(),
  val filteredAlerts: List<DisasterAlert> = emptyList(),
  val query: String = "",
  val selectedType: DisasterType? = null,
  val selectedSeverity: com.example.domain.model.AlertSeverity? = null,
  val selectedAlert: DisasterAlert? = null
)

class DisasterAlertsViewModel(
  private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {
  private val _uiState = MutableStateFlow(DisasterAlertsUiState())
  val uiState: StateFlow<DisasterAlertsUiState> = _uiState.asStateFlow()

  init {
    refresh()
  }

  fun refresh() {
    val alerts = RamisaSafetyEngine.sampleDisasterAlerts(clock())
    _uiState.update { state ->
      val filtered = RamisaSafetyEngine.filterDisasterAlerts(
        alerts = alerts,
        areaQuery = state.query,
        type = state.selectedType,
        severity = state.selectedSeverity,
        nowMillis = clock()
      )
      state.copy(
        alerts = alerts,
        filteredAlerts = filtered,
        selectedAlert = state.selectedAlert?.let { selected -> alerts.firstOrNull { it.id == selected.id } }
      )
    }
  }

  fun updateQuery(query: String) {
    _uiState.update { it.copy(query = query) }
    refresh()
  }

  fun toggleType(type: DisasterType?) {
    _uiState.update { state ->
      state.copy(selectedType = type.takeUnless { value -> value == state.selectedType })
    }
    refresh()
  }

  fun toggleSeverity(severity: com.example.domain.model.AlertSeverity?) {
    _uiState.update { state ->
      state.copy(selectedSeverity = severity.takeUnless { value -> value == state.selectedSeverity })
    }
    refresh()
  }

  fun selectAlert(alert: DisasterAlert) {
    _uiState.update { it.copy(selectedAlert = alert) }
  }

  fun clearSelectedAlert() {
    _uiState.update { it.copy(selectedAlert = null) }
  }
}

// ---------------------------------------------------------------------------
// Feature 7: Vehicle Breakdown Assistance
// ---------------------------------------------------------------------------

data class BreakdownAssistanceUiState(
  val vehicleDescription: String = "",
  val problemType: String = "Flat tyre / puncture",
  val note: String = "",
  val location: GeoLocation? = null,
  val isLocating: Boolean = false,
  val bundle: BreakdownAssistanceBundle? = null,
  val locationMessage: String? = null
)

class BreakdownAssistanceViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(BreakdownAssistanceUiState())
  val uiState: StateFlow<BreakdownAssistanceUiState> = _uiState.asStateFlow()

  fun updateVehicleDescription(value: String) = _uiState.update { it.copy(vehicleDescription = value) }
  fun updateProblemType(value: String) = _uiState.update { it.copy(problemType = value) }
  fun updateNote(value: String) = _uiState.update { it.copy(note = value) }

  fun useCurrentLocation() {
    if (_uiState.value.isLocating) return
    _uiState.update { it.copy(isLocating = true, locationMessage = null) }
    viewModelScope.launch(Dispatchers.IO) {
      val location = runCatching {
        EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
      }.getOrNull()
      _uiState.update { state ->
        if (location?.isAvailable == true) {
          state.copy(
            location = location,
            isLocating = false,
            locationMessage = "Location added: ${location.addressName}"
          )
        } else {
          state.copy(
            isLocating = false,
            locationMessage = "Location unavailable. You can still share vehicle and problem details."
          )
        }
      }
    }
  }

  fun generateAssistance() {
    val state = _uiState.value
    val bundle = RamisaSafetyEngine.buildBreakdownAssistance(
      vehicleDescription = state.vehicleDescription,
      problemType = state.problemType,
      location = state.location,
      note = state.note
    )
    _uiState.update { it.copy(bundle = bundle) }
  }
}

// ---------------------------------------------------------------------------
// Feature 8: Missing Person Mode
// ---------------------------------------------------------------------------

data class MissingPersonUiState(
  val fullName: String = "",
  val age: String = "",
  val physicalDescription: String = "",
  val clothingDescription: String = "",
  val lastSeenLocation: String = "",
  val lastSeenTime: String = "",
  val medicalNotes: String = "",
  val guardianName: String = "",
  val guardianPhone: String = "",
  val additionalInfo: String = "",
  val generatedDocuments: MissingPersonDocuments? = null,
  val savedAlerts: List<MissingPersonAlert> = emptyList(),
  val errorMessage: String? = null
)

class MissingPersonViewModel(
  private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {
  private val _uiState = MutableStateFlow(MissingPersonUiState())
  val uiState: StateFlow<MissingPersonUiState> = _uiState.asStateFlow()

  fun updateFullName(value: String) = _uiState.update { it.copy(fullName = value, errorMessage = null) }
  fun updateAge(value: String) = _uiState.update { it.copy(age = value) }
  fun updatePhysicalDescription(value: String) = _uiState.update { it.copy(physicalDescription = value) }
  fun updateClothingDescription(value: String) = _uiState.update { it.copy(clothingDescription = value) }
  fun updateLastSeenLocation(value: String) = _uiState.update { it.copy(lastSeenLocation = value, errorMessage = null) }
  fun updateLastSeenTime(value: String) = _uiState.update { it.copy(lastSeenTime = value) }
  fun updateMedicalNotes(value: String) = _uiState.update { it.copy(medicalNotes = value) }
  fun updateGuardianName(value: String) = _uiState.update { it.copy(guardianName = value) }
  fun updateGuardianPhone(value: String) = _uiState.update { it.copy(guardianPhone = value) }
  fun updateAdditionalInfo(value: String) = _uiState.update { it.copy(additionalInfo = value) }

  fun generateAlert(): MissingPersonAlert? {
    val state = _uiState.value
    if (state.fullName.isBlank() || state.lastSeenLocation.isBlank()) {
      _uiState.update {
        it.copy(errorMessage = "Enter the missing person's name and last seen location.")
      }
      return null
    }
    val alert = MissingPersonAlert(
      id = "mp_${clock()}",
      fullName = state.fullName.trim(),
      age = state.age.trim(),
      physicalDescription = state.physicalDescription.trim(),
      clothingDescription = state.clothingDescription.trim(),
      lastSeenLocation = state.lastSeenLocation.trim(),
      lastSeenTime = state.lastSeenTime.trim().ifBlank { "Time not stated" },
      medicalNotes = state.medicalNotes.trim(),
      guardianName = state.guardianName.trim(),
      guardianPhone = state.guardianPhone.trim(),
      additionalInfo = state.additionalInfo.trim(),
      createdAtMillis = clock()
    )
    val documents = RamisaSafetyEngine.buildMissingPersonDocuments(alert)
    _uiState.update {
      it.copy(
        generatedDocuments = documents,
        savedAlerts = listOf(alert) + it.savedAlerts,
        errorMessage = null
      )
    }
    return alert
  }

  fun loadSample() {
    _uiState.update {
      it.copy(
        fullName = "Rafiq Hasan (রফিক হাসান)",
        age = "72",
        physicalDescription = "5'6\", grey hair, walks with a wooden cane",
        clothingDescription = "White panjabi, grey pajama, blue sandals",
        lastSeenLocation = "Near Dhanmondi 27 bus stop, Dhaka",
        lastSeenTime = "Today 5:30 PM",
        medicalNotes = "Diabetes and mild memory loss (may be disoriented)",
        guardianName = "Ayesha Hasan",
        guardianPhone = "+8801712345678",
        additionalInfo = "May have boarded a rickshaw toward Mohammadpur",
        errorMessage = null
      )
    }
  }

  fun clearDraft() {
    _uiState.value = MissingPersonUiState(savedAlerts = _uiState.value.savedAlerts)
  }
}

// ---------------------------------------------------------------------------
// Feature 13: AI Emergency Voice-to-Report
// ---------------------------------------------------------------------------

data class VoiceToReportUiState(
  val transcript: String = "",
  val location: GeoLocation? = null,
  val report: VoiceIncidentReport? = null,
  val isLocating: Boolean = false,
  val errorMessage: String? = null
)

class VoiceToReportViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(VoiceToReportUiState())
  val uiState: StateFlow<VoiceToReportUiState> = _uiState.asStateFlow()

  fun updateTranscript(value: String) {
    _uiState.update { it.copy(transcript = value, errorMessage = null) }
  }

  fun loadEnglishSample() {
    _uiState.update {
      it.copy(
        transcript = "I am near Shahbagh bus stop. A CNG driver threatened me and another passenger with a rod. " +
          "There are 2 men in the CNG, plate number 123456. I am not physically injured but I am scared and need help.",
        report = null,
        errorMessage = null
      )
    }
  }

  fun loadBanglaSample() {
    _uiState.update {
      it.copy(
        transcript = "আমি ধানমন্ডি ২৭ নম্বর রোডে আছি। রিকশাচালক রাস্তা ভুল করে নির্জন গলিতে নিয়ে গেছে এবং আমার সাথে খারাপ ব্যবহার করেছে। " +
          "আমার কোনো আঘাত নেই তবে সাহায্য দরকার।",
        report = null,
        errorMessage = null
      )
    }
  }

  fun useCurrentLocation() {
    if (_uiState.value.isLocating) return
    _uiState.update { it.copy(isLocating = true) }
    viewModelScope.launch(Dispatchers.IO) {
      val location = runCatching {
        EmergencyLocationManager.getAccurateEmergencyCoordinates(getApplication())
      }.getOrNull()
      _uiState.update {
        it.copy(
          location = if (location?.isAvailable == true) location else null,
          isLocating = false,
          errorMessage = if (location?.isAvailable == true) null else "Location unavailable — keeping transcript-only report."
        )
      }
    }
  }

  fun generateReport() {
    val state = _uiState.value
    if (state.transcript.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Enter a transcript or load a sample first.") }
      return
    }
    val report = RamisaSafetyEngine.buildVoiceIncidentReport(
      transcript = state.transcript,
      location = state.location
    )
    _uiState.update { it.copy(report = report, errorMessage = null) }
  }
}

// ---------------------------------------------------------------------------
// Feature 14: AI Multimodal Hazard Detection
// ---------------------------------------------------------------------------

data class MultimodalHazardUiState(
  val visualTags: Set<String> = emptySet(),
  val customTag: String = "",
  val hintText: String = "",
  val averageColorHex: String = "",
  val brightness: Float? = null,
  val pickedImageName: String = "",
  val result: MultimodalHazardResult? = null,
  val message: String? = null
)

class MultimodalHazardViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(MultimodalHazardUiState())
  val uiState: StateFlow<MultimodalHazardUiState> = _uiState.asStateFlow()

  fun toggleVisualTag(tag: String) {
    _uiState.update { state ->
      val next = if (tag in state.visualTags) state.visualTags - tag else state.visualTags + tag
      state.copy(visualTags = next, message = null)
    }
  }

  fun updateCustomTag(value: String) = _uiState.update { it.copy(customTag = value) }
  fun updateHintText(value: String) = _uiState.update { it.copy(hintText = value) }
  fun updateAverageColorHex(value: String) = _uiState.update { it.copy(averageColorHex = value) }
  fun updateBrightness(value: String) {
    _uiState.update { it.copy(brightness = value.toFloatOrNull()?.coerceIn(0f, 1f)) }
  }

  fun addCustomTag() {
    val tag = _uiState.value.customTag.trim()
    if (tag.isBlank()) return
    _uiState.update { state ->
      state.copy(visualTags = state.visualTags + tag.take(32), customTag = "", message = null)
    }
  }

  fun setPickedImageInfo(fileName: String, averageColorHex: String, brightness: Float) {
    _uiState.update {
      it.copy(
        pickedImageName = fileName,
        averageColorHex = averageColorHex,
        brightness = brightness,
        message = "Image analyzed on-device for average color and brightness. Add visual tags for better accuracy."
      )
    }
  }

  fun analyze() {
    val state = _uiState.value
    val tags = state.visualTags.toList()
    val result = RamisaSafetyEngine.analyzeHazardImageFallback(
      visualTags = tags,
      averageColorHex = state.averageColorHex.ifBlank { null },
      brightness = state.brightness,
      hintText = state.hintText,
      fileName = state.pickedImageName
    )
    _uiState.update {
      it.copy(
        result = result,
        message = "Offline multimodal analysis complete. Human review and confirmation required before submitting a report."
      )
    }
  }

  fun reset() {
    _uiState.value = MultimodalHazardUiState()
  }
}

// ---------------------------------------------------------------------------
// Feature 15: AI Emergency Assistant (Verified RAG)
// ---------------------------------------------------------------------------

data class VerifiedAssistantUiState(
  val query: String = "",
  val answer: VerifiedRagAnswer? = null,
  val history: List<VerifiedRagAnswer> = emptyList()
)

class VerifiedAssistantViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(VerifiedAssistantUiState())
  val uiState: StateFlow<VerifiedAssistantUiState> = _uiState.asStateFlow()

  fun updateQuery(value: String) = _uiState.update { it.copy(query = value) }

  fun ask(question: String = _uiState.value.query) {
    val trimmed = question.trim()
    if (trimmed.isBlank()) return
    val answer = RamisaSafetyEngine.answerVerifiedEmergencyQuery(trimmed)
    _uiState.update { state ->
      state.copy(
        query = trimmed,
        answer = answer,
        history = (listOf(answer) + state.history).take(5)
      )
    }
  }

  fun askSuggested(index: Int) {
    val question = SUGGESTED_QUESTIONS.getOrNull(index) ?: return
    _uiState.update { it.copy(query = question) }
    ask(question)
  }

  fun clear() {
    _uiState.value = VerifiedAssistantUiState()
  }

  companion object {
    val SUGGESTED_QUESTIONS = listOf(
      "What should I do if there is a fire in my building?",
      "How do I stay safe during a flood or cyclone?",
      "How do I stop severe bleeding before help arrives?",
      "What are the steps after a road accident?",
      "I shared an OTP or got a blackmail threat — what now?",
      "How do I report a missing child?",
      "Where can I get free legal aid or file a GD?",
      "I feel panic after an assault — how can I get support?"
    )
  }
}

// ---------------------------------------------------------------------------
// Feature 16: AI Incident Classification
// ---------------------------------------------------------------------------

data class IncidentClassifierUiState(
  val situation: RamisaSafetyEngine.IncidentSituation? = null,
  val note: String = "",
  val triggerType: TriggerType = TriggerType.SOS_BUTTON,
  val location: GeoLocation? = null,
  val summary: RamisaSafetyEngine.IncidentSummaryResult =
    RamisaSafetyEngine.classifyAndSummarizeIncident(RamisaSafetyEngine.IncidentContextInput()),
  val classification: RamisaSafetyEngine.IncidentClassificationResult =
    RamisaSafetyEngine.classifyIncident(RamisaSafetyEngine.IncidentContextInput()),
  val guidance: VerifiedRagAnswer? = null
)

class IncidentClassifierViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(IncidentClassifierUiState())
  val uiState: StateFlow<IncidentClassifierUiState> = _uiState.asStateFlow()

  init { recompute() }

  fun selectSituation(situation: RamisaSafetyEngine.IncidentSituation?) {
    _uiState.update { state ->
      state.copy(situation = situation.takeUnless { it == state.situation })
    }
    recompute()
  }

  fun updateNote(note: String) {
    _uiState.update { it.copy(note = note) }
    recompute()
  }

  fun setTriggerType(triggerType: TriggerType) {
    _uiState.update { it.copy(triggerType = triggerType) }
    recompute()
  }

  fun setLocation(location: GeoLocation?) {
    _uiState.update { it.copy(location = location) }
    recompute()
  }

  fun loadSample(text: String) {
    _uiState.update { it.copy(note = text, situation = null) }
    recompute()
  }

  fun loadGuidanceForDomain() {
    val domain = _uiState.value.classification.domain
    val query = when (domain) {
      RamisaSafetyEngine.IncidentDomain.MEDICAL -> "severe bleeding injury first aid"
      RamisaSafetyEngine.IncidentDomain.PHYSICAL -> "violence assault harassment crisis support"
      RamisaSafetyEngine.IncidentDomain.ENVIRONMENTAL -> "fire smoke evacuation"
      RamisaSafetyEngine.IncidentDomain.ROAD -> "road accident response"
      RamisaSafetyEngine.IncidentDomain.CYBER -> "cyber fraud phishing blackmail"
    }
    val guidance = RamisaSafetyEngine.answerVerifiedEmergencyQuery(query)
    _uiState.update { it.copy(guidance = guidance) }
  }

  private fun recompute() {
    val state = _uiState.value
    val input = RamisaSafetyEngine.IncidentContextInput(
      triggerType = state.triggerType,
      selectedSituation = state.situation,
      userNote = state.note,
      location = state.location?.takeIf { it.isAvailable }
    )
    _uiState.update {
      it.copy(
        summary = RamisaSafetyEngine.classifyAndSummarizeIncident(input),
        classification = RamisaSafetyEngine.classifyIncident(input)
      )
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 18: AI Evidence Analysis & Organizer
// ---------------------------------------------------------------------------

data class EvidenceAnalyzerUiState(
  val items: List<EvidenceInput> = emptyList(),
  val draftType: EvidenceType = EvidenceType.TEXT_NOTE,
  val draftLabel: String = "",
  val draftText: String = "",
  val bundle: EvidenceBundle? = null,
  val message: String? = null
)

class EvidenceAnalyzerViewModel(
  private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {
  private val _uiState = MutableStateFlow(EvidenceAnalyzerUiState())
  val uiState: StateFlow<EvidenceAnalyzerUiState> = _uiState.asStateFlow()

  fun setDraftType(type: EvidenceType) = _uiState.update { it.copy(draftType = type) }
  fun updateDraftLabel(value: String) = _uiState.update { it.copy(draftLabel = value) }
  fun updateDraftText(value: String) = _uiState.update { it.copy(draftText = value) }

  fun addDraft() {
    val state = _uiState.value
    val label = state.draftLabel.trim()
    val text = state.draftText.trim()
    if (label.isBlank() && text.isBlank()) {
      _uiState.update { it.copy(message = "Add a label or extracted text before adding evidence.") }
      return
    }
    val item = EvidenceInput(
      id = "ev_${clock()}_${state.items.size + 1}",
      type = state.draftType,
      label = label.ifBlank { "Evidence note #${state.items.size + 1}" },
      extractedText = text,
      capturedAtMillis = clock()
    )
    _uiState.update {
      it.copy(
        items = it.items + item,
        draftLabel = "",
        draftText = "",
        bundle = null,
        message = "Evidence item added locally. Generate the bundle when ready."
      )
    }
  }

  fun addSampleItems() {
    val now = clock()
    val samples = listOf(
      EvidenceInput(
        id = "ev_sample_1_$now",
        type = EvidenceType.AUDIO,
        label = "Voice note transcript — threat call",
        extractedText = "Caller demanded bKash OTP and threatened to share edited photo. Number 01700000000.",
        capturedAtMillis = now - 25 * 60_000L
      ),
      EvidenceInput(
        id = "ev_sample_2_$now",
        type = EvidenceType.IMAGE,
        label = "Screenshot — suspicious link and profile",
        extractedText = "Fake profile URL https://example.invalid/verify asking for OTP and PIN; sender claimed bKash reward.",
        capturedAtMillis = now - 18 * 60_000L
      ),
      EvidenceInput(
        id = "ev_sample_3_$now",
        type = EvidenceType.TEXT_NOTE,
        label = "Witness note",
        extractedText = "CNG plate 123456, driver and one passenger; incident near Shahbagh bus stop at 9:15 PM.",
        capturedAtMillis = now - 10 * 60_000L
      )
    )
    _uiState.update {
      it.copy(
        items = (it.items + samples).distinctBy { item -> item.id },
        bundle = null,
        message = "Sample audio transcript, image note and text note added."
      )
    }
  }

  fun removeItem(id: String) {
    _uiState.update { state ->
      state.copy(items = state.items.filterNot { it.id == id }, bundle = null)
    }
  }

  fun generateBundle() {
    val state = _uiState.value
    if (state.items.isEmpty()) {
      _uiState.update { it.copy(message = "Add at least one evidence item first.") }
      return
    }
    val bundle = RamisaSafetyEngine.structureEvidenceBundle(state.items, clock())
    _uiState.update {
      it.copy(
        bundle = bundle,
        message = "Evidence bundle generated with ${bundle.items.size} categorized item(s)."
      )
    }
  }

  fun clearAll() {
    _uiState.value = EvidenceAnalyzerUiState()
  }
}
