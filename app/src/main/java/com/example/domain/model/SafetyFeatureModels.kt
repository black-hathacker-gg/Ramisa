package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Feature 1/4: Universal SOS + Fire & Disaster Alerts
// ---------------------------------------------------------------------------

enum class DisasterType(val labelEn: String, val labelBn: String) {
  FIRE("Fire", "আগুন"),
  FLOOD("Flood", "বন্যা"),
  CYCLONE("Cyclone", "ঘূর্ণিঝড়"),
  EARTHQUAKE("Earthquake", "ভূমিকম্প"),
  STORM("Storm / Lightning", "ঝড় / বজ্রপাত"),
  LANDSLIDE("Landslide", "ভূমিধস"),
  OTHER("Other disaster", "অন্যান্য দুর্যোগ")
}

enum class AlertSeverity(val labelEn: String, val labelBn: String, val priority: Int) {
  CRITICAL("Critical", "অতি জরুরি", 3),
  WARNING("Warning", "সতর্কতা", 2),
  ADVISORY("Advisory", "পরামর্শ", 1),
  WATCH("Watch", "নজরদারি", 0)
}

data class DisasterAlert(
  val id: String,
  val type: DisasterType,
  val severity: AlertSeverity,
  val titleEn: String,
  val titleBn: String,
  val area: String,
  val messageEn: String,
  val messageBn: String,
  val issuedAtMillis: Long,
  val expiresAtMillis: Long,
  val source: String,
  val checklistEn: List<String>,
  val checklistBn: List<String>
) {
  fun isActive(nowMillis: Long = System.currentTimeMillis()): Boolean = expiresAtMillis > nowMillis
}

// ---------------------------------------------------------------------------
// Feature 7: Vehicle Breakdown Assistance
// ---------------------------------------------------------------------------

data class BreakdownHotline(
  val labelEn: String,
  val labelBn: String,
  val number: String,
  val purposeEn: String
)

data class BreakdownAssistanceBundle(
  val vehicleDescription: String,
  val problemType: String,
  val safetyChecklist: List<String>,
  val hotlines: List<BreakdownHotline>,
  val shareMessage: String,
  val locationAvailable: Boolean
)

// ---------------------------------------------------------------------------
// Feature 8: Missing Person Mode
// ---------------------------------------------------------------------------

data class MissingPersonAlert(
  val id: String,
  val fullName: String,
  val age: String,
  val physicalDescription: String,
  val clothingDescription: String,
  val lastSeenLocation: String,
  val lastSeenTime: String,
  val medicalNotes: String = "",
  val guardianName: String = "",
  val guardianPhone: String = "",
  val additionalInfo: String = "",
  val createdAtMillis: Long = System.currentTimeMillis()
)

data class MissingPersonDocuments(
  val shareMessage: String,
  val gdDraft: String,
  val helplines: List<String>
)

// ---------------------------------------------------------------------------
// Feature 13: AI Emergency Voice-to-Report
// ---------------------------------------------------------------------------

data class VoiceIncidentReport(
  val transcript: String,
  val categoryEn: String,
  val categoryBn: String,
  val domainName: String,
  val summary: String,
  val locationText: String,
  val timestampMillis: Long,
  val formattedTime: String,
  val involvedDetails: List<String>,
  val recommendedActions: List<String>,
  val reportText: String
)

// ---------------------------------------------------------------------------
// Feature 14: AI Multimodal Hazard Detection
// ---------------------------------------------------------------------------

data class MultimodalHazardResult(
  val detectedCategory: HazardCategory,
  val hazardLabelEn: String,
  val hazardLabelBn: String,
  val confidence: Float,
  val indicators: List<String>,
  val suggestedTitle: String,
  val suggestedObservation: String,
  val suggestedArea: String,
  val suggestedTtlHours: Int,
  val requiresHumanReview: Boolean = true,
  val methodology: String
)

// ---------------------------------------------------------------------------
// Feature 15: AI Emergency Assistant (Verified RAG)
// ---------------------------------------------------------------------------

data class VerifiedKnowledgeEntry(
  val id: String,
  val titleEn: String,
  val titleBn: String,
  val source: String,
  val sourceUrl: String,
  val keywords: List<String>,
  val stepsEn: List<String>,
  val stepsBn: List<String>,
  val reviewed: String
)

data class VerifiedRagAnswer(
  val query: String,
  val matchedEntries: List<VerifiedKnowledgeEntry>,
  val answerText: String,
  val citations: List<String>,
  val grounded: Boolean,
  val disclaimer: String
)

// ---------------------------------------------------------------------------
// Feature 18: AI Evidence Analysis & Organizer
// ---------------------------------------------------------------------------

enum class EvidenceType(val labelEn: String, val labelBn: String) {
  AUDIO("Audio", "অডিও"),
  IMAGE("Image", "ছবি"),
  TEXT_NOTE("Text note", "লেখা নোট")
}

data class EvidenceInput(
  val id: String = "",
  val type: EvidenceType,
  val label: String = "",
  val extractedText: String = "",
  val capturedAtMillis: Long = System.currentTimeMillis(),
  val tags: List<String> = emptyList()
)

data class StructuredEvidenceItem(
  val id: String,
  val type: EvidenceType,
  val label: String,
  val extractedText: String,
  val capturedAtMillis: Long,
  val formattedTime: String,
  val category: String,
  val tags: List<String>,
  val summaryLine: String
)

data class EvidenceBundle(
  val items: List<StructuredEvidenceItem>,
  val generatedAtMillis: Long,
  val shareableText: String,
  val suggestedFileName: String
)

// ---------------------------------------------------------------------------
// Feature 20: Post-Incident Assistance
// ---------------------------------------------------------------------------

enum class PostIncidentCategory(val labelEn: String, val labelBn: String) {
  MEDICAL("Medical", "চিকিৎসা"),
  LEGAL("Legal", "আইনি"),
  PSYCHOLOGICAL("Psychological", "মানসিক সহায়তা"),
  SHELTER("Shelter", "আশ্রয়")
}

data class PostIncidentResource(
  val id: String,
  val category: PostIncidentCategory,
  val name: String,
  val contact: String,
  val description: String,
  val hours: String = "See provider for hours"
)

fun formatEvidenceTime(millis: Long): String =
  SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
