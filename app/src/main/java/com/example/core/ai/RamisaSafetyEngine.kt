package com.example.core.ai

import com.example.domain.model.AlertSeverity
import com.example.domain.model.AudioInputSource
import com.example.domain.model.BreakdownAssistanceBundle
import com.example.domain.model.BreakdownHotline
import com.example.domain.model.DisasterAlert
import com.example.domain.model.DisasterType
import com.example.domain.model.EmergencyContact
import com.example.domain.model.EvidenceBundle
import com.example.domain.model.EvidenceInput
import com.example.domain.model.EvidenceType
import com.example.domain.model.GeoLocation
import com.example.domain.model.HazardCategory
import com.example.domain.model.HazardReport
import com.example.domain.model.MissingPersonAlert
import com.example.domain.model.MissingPersonDocuments
import com.example.domain.model.MultimodalHazardResult
import com.example.domain.model.PostIncidentCategory
import com.example.domain.model.PostIncidentResource
import com.example.domain.model.StructuredEvidenceItem
import com.example.domain.model.TriggerType
import com.example.domain.model.UserProfile
import com.example.domain.model.VerifiedKnowledgeEntry
import com.example.domain.model.VerifiedRagAnswer
import com.example.domain.model.VoiceIncidentReport
import com.example.domain.model.formatEvidenceTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Centralized, deterministic on-device intelligence coordinator for RAMISA.
 *
 * Replaces fragmented AI/scoring concepts with one transparent module covering:
 * 1. Acoustic event triage (paired with on-device YAMNet + AcousticAlertGate)
 * 2. Unified CyberGuard threat analysis (phishing, blackmail, impersonation, cyberbullying)
 * 3. Non-blocking incident classification and SOS summary preparation
 *
 * Invariant: this engine never delays, suppresses, or autonomously dispatches SOS.
 */
object RamisaSafetyEngine {

  const val CAN_AUTONOMOUSLY_TRIGGER_SOS = false
  const val CAN_DELAY_SOS = false

  // ---------------------------------------------------------------------------
  // 1. Acoustic Signal Triage (Specific, Testable Event)
  // ---------------------------------------------------------------------------

  data class AcousticTriageResult(
    val isCandidateAlert: Boolean,
    val shouldOfferPrompt: Boolean,
    val label: String,
    val explanation: String,
    val methodology: String
  )

  fun evaluateAcousticSignal(
    screamScore: Float?,
    source: AudioInputSource,
    gateTriggered: Boolean,
    scoreThreshold: Float = 0.65f
  ): AcousticTriageResult {
    val score = screamScore?.takeIf { it.isFinite() } ?: 0f
    val candidate = score >= scoreThreshold
    val promptAllowed = source == AudioInputSource.LIVE_MICROPHONE && gateTriggered
    val label = when {
      source == AudioInputSource.NONE -> "No audio sample analysed"
      source == AudioInputSource.MANUAL_PREVIEW -> "Manual confirmation preview"
      source == AudioInputSource.PRERECORDED_REPLAY -> "Bundled speech replay (alerts disabled)"
      promptAllowed -> "Repeated scream-like audio pattern"
      candidate -> "Single high screaming-class window"
      else -> "No repeated scream pattern observed"
    }
    val explanation = when {
      source == AudioInputSource.MANUAL_PREVIEW ->
        "Interface preview only. No audio was analysed and no alert can be sent."
      source == AudioInputSource.PRERECORDED_REPLAY ->
        "Executed on bundled test audio. Live SOS prompts are blocked for replay inputs."
      promptAllowed ->
        "Two successive live 0.975s windows crossed the $scoreThreshold Screaming class threshold. Confirm only if you need SOS."
      candidate ->
        "One window crossed $scoreThreshold; waiting for confirmation window before offering an opt-in prompt."
      else ->
        "Sound categories do not establish safety or danger. Manual SOS remains immediately available."
    }
    return AcousticTriageResult(
      isCandidateAlert = candidate,
      shouldOfferPrompt = promptAllowed,
      label = label,
      explanation = explanation,
      methodology = "On-device YAMNet Screaming class gate (threshold=$scoreThreshold, consecutive windows=2, live mic only)."
    )
  }

  // ---------------------------------------------------------------------------
  // 2. Unified CyberGuard Threat Analysis
  // ---------------------------------------------------------------------------

  enum class CyberThreatCategory(
    val titleEn: String,
    val titleBn: String,
    val priorityDesk: String
  ) {
    PHISHING("Phishing & Credential Theft", "ফিশিং ও তথ্য চুরি", "BTRC (100) & Bank/MFS Fraud Desk"),
    BLACKMAIL_EXTORTION("Blackmail & Sextortion", "ব্ল্যাকমেইল ও ভয়ভীতি", "Police Cyber Support for Women (01320000888)"),
    IMPERSONATION("Impersonation & Fake Profile", "ফেক আইডি ও ছদ্মবেশ", "Police Cyber Support for Women (01320000888)"),
    CYBERBULLYING_HARASSMENT("Cyberbullying & Doxing", "সাইবার হয়রানি ও ডক্সিং", "CID Cyber Police Centre (01769691522)")
  }

  enum class CyberSignalFlag(val labelEn: String, val labelBn: String) {
    SUSPICIOUS_LINK_OR_OTP("Suspicious link, OTP, PIN, or MFS request", "সন্দেহজনক লিংক, ওটিপি বা পিন চাওয়া"),
    EXTORTION_OR_MEDIA_THREAT("Threat to leak photos/videos or demand money", "ছবি/ভিডিও ফাঁসের হুমকি বা টাকা দাবি"),
    FAKE_PROFILE_OR_IMPERSONATION("Fake account using your name or photos", "আপনার নাম বা ছবি ব্যবহার করে ফেক আইডি"),
    REPEATED_HARASSMENT_OR_DOXING("Repeated threats, stalking, or personal info leak", "ধারাবাহিক হুমকি বা ব্যক্তিগত তথ্য প্রকাশ")
  }

  data class CyberThreatInput(
    val suspiciousTextOrUrl: String,
    val incidentNotes: String = "",
    val selectedSignals: Set<CyberSignalFlag> = emptySet(),
    val timestampMillis: Long = System.currentTimeMillis()
  )

  data class CyberThreatAssessment(
    val detectedCategories: List<CyberThreatCategory>,
    val matchedIndicators: List<String>,
    val immediateActions: List<String>,
    val preservationChecklist: List<String>,
    val recommendedContacts: List<String>,
    val evidencePacketSummary: String,
    val transparentMethodology: String,
    val urgencyLevel: String = "Routine",
    val urgencyGuidance: String = "",
    val indicatorExplanations: List<String> = emptyList()
  )

  fun analyzeCyberThreat(input: CyberThreatInput): CyberThreatAssessment {
    val combined = "${input.suspiciousTextOrUrl} ${input.incidentNotes}".lowercase(Locale.US)
    val categories = linkedSetOf<CyberThreatCategory>()
    val indicators = mutableListOf<String>()

    val phishingKeywords = listOf("http://", "https://", "bit.ly", "tinyurl", "otp", "pin", "password", "verify", "suspended", "bkash", "nagad", "rocket", "login", "winner", "prize")
    val blackmailKeywords = listOf("leak", "nude", "video", "photo", "viral", "pay", "money", "taka", "blackmail", "extort", "expose", "send tk", "ব্ল্যাকমেইল", "ভাইরাল", "টাকা")
    val impersonationKeywords = listOf("fake id", "fake account", "impersonat", "clone", "pretending", "my photo", "my name", "profile link", "ফেক আইডি", "ভুয়া অ্যাকাউন্ট")
    val harassmentKeywords = listOf("kill", "rape", "acid", "follow", "address", "phone number", "dox", "harass", "stalk", "slur", "threat", "হুমকি", "হয়রানি")

    if (CyberSignalFlag.SUSPICIOUS_LINK_OR_OTP in input.selectedSignals) {
      categories += CyberThreatCategory.PHISHING
      indicators += "Flagged suspicious link, OTP, PIN, or MFS credential request"
    }
    val hitPhish = phishingKeywords.filter { combined.contains(it) }
    if (hitPhish.isNotEmpty()) {
      categories += CyberThreatCategory.PHISHING
      indicators += "Text matched phishing/credential keywords: ${hitPhish.take(4).joinToString(", ")}"
    }

    if (CyberSignalFlag.EXTORTION_OR_MEDIA_THREAT in input.selectedSignals) {
      categories += CyberThreatCategory.BLACKMAIL_EXTORTION
      indicators += "Flagged extortion or private media leak threat"
    }
    val hitBlackmail = blackmailKeywords.filter { combined.contains(it) }
    if (hitBlackmail.isNotEmpty()) {
      categories += CyberThreatCategory.BLACKMAIL_EXTORTION
      indicators += "Text matched extortion/blackmail indicators: ${hitBlackmail.take(4).joinToString(", ")}"
    }

    if (CyberSignalFlag.FAKE_PROFILE_OR_IMPERSONATION in input.selectedSignals) {
      categories += CyberThreatCategory.IMPERSONATION
      indicators += "Flagged fake profile or identity misuse"
    }
    val hitImpersonation = impersonationKeywords.filter { combined.contains(it) }
    if (hitImpersonation.isNotEmpty()) {
      categories += CyberThreatCategory.IMPERSONATION
      indicators += "Text matched impersonation indicators: ${hitImpersonation.take(4).joinToString(", ")}"
    }

    if (CyberSignalFlag.REPEATED_HARASSMENT_OR_DOXING in input.selectedSignals) {
      categories += CyberThreatCategory.CYBERBULLYING_HARASSMENT
      indicators += "Flagged repeated harassment, stalking, or doxing"
    }
    val hitHarassment = harassmentKeywords.filter { combined.contains(it) }
    if (hitHarassment.isNotEmpty()) {
      categories += CyberThreatCategory.CYBERBULLYING_HARASSMENT
      indicators += "Text matched harassment/doxing indicators: ${hitHarassment.take(4).joinToString(", ")}"
    }

    val actions = linkedSetOf<String>()
    val contacts = linkedSetOf<String>()

    if (CyberThreatCategory.BLACKMAIL_EXTORTION in categories) {
      actions += "Do NOT pay money or send more photos/videos; extortion demands escalate after payment."
      actions += "Do NOT delete chats yet — capture unedited screenshots with dates, handles, and payment numbers."
      contacts += "Police Cyber Support for Women (PCSW): 01320000888 / cybersupport.women@police.gov.bd"
      contacts += "CID Cyber Police Centre: 01769691522 (media takedown & extortion)"
    }
    if (CyberThreatCategory.PHISHING in categories) {
      actions += "Do NOT open suspicious links or share OTPs/PINs (bKash, Nagad, email, or social accounts)."
      actions += "If you entered credentials, immediately change passwords, revoke active sessions, and turn on 2FA."
      contacts += "BTRC Cyber Takedown Cell: 100 (malicious link reporting)"
    }
    if (CyberThreatCategory.IMPERSONATION in categories) {
      actions += "Copy the exact profile URL/ID of the impersonating account before reporting or blocking."
      actions += "Report the fake account in-platform as impersonation and alert close contacts not to respond."
      contacts += "Police Cyber Support for Women (PCSW): 01320000888"
    }
    if (CyberThreatCategory.CYBERBULLYING_HARASSMENT in categories) {
      actions += "Mute/restrict the sender after capturing URLs and timestamps; lock down privacy settings."
      actions += "If physical threats or home/work addresses are shared, notify trusted contacts and call 999 or file a Thana GD."
      contacts += "National Emergency: 999 (if physical threat is imminent)"
      contacts += "CID Cyber Police Centre: 01769691522"
    }
    if (categories.isEmpty()) {
      actions += "Select any observed signals or paste suspicious messages/URLs above to see tailored actions."
      actions += "Capture full screenshots with visible URLs and timestamps before blocking any account."
      contacts += "Police Cyber Support for Women (PCSW): 01320000888"
    }

    val checklist = listOf(
      "Full unedited screenshots showing sender profile name and timestamps",
      "Exact account URL / numeric ID or offending link saved in text",
      "Any phone/MFS account numbers used in threats or scams",
      "Original conversation kept intact until reviewed by Cyber Support"
    )

    val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(input.timestampMillis))
    val categorySummary = if (categories.isEmpty()) "Unclassified digital safety concern"
      else categories.joinToString(" + ") { it.titleEn }

    val packet = buildString {
      appendLine("RAMISA CYBER INCIDENT EVIDENCE PACKET")
      appendLine("Timestamp: $formattedTime")
      appendLine("Classification: $categorySummary")
      if (indicators.isNotEmpty()) {
        appendLine("Matched Signals:")
        indicators.forEach { appendLine("- $it") }
      }
      if (input.suspiciousTextOrUrl.isNotBlank()) {
        appendLine("Submitted Message / URL:")
        appendLine(input.suspiciousTextOrUrl.trim())
      }
      if (input.incidentNotes.isNotBlank()) {
        appendLine("Additional Notes:")
        appendLine(input.incidentNotes.trim())
      }
      appendLine("Recommended Contacts:")
      contacts.forEach { appendLine("- $it") }
    }.trimEnd()

    val urgency = when {
      CyberThreatCategory.BLACKMAIL_EXTORTION in categories || CyberThreatCategory.CYBERBULLYING_HARASSMENT in categories -> "CRITICAL"
      CyberThreatCategory.IMPERSONATION in categories || CyberThreatCategory.PHISHING in categories -> "HIGH"
      else -> "ROUTINE"
    }
    val urgencyGuidance = when (urgency) {
      "CRITICAL" -> "Treat as urgent: do not pay or comply, preserve evidence now, and contact PCSW/CID or call 999 if there is an immediate physical threat."
      "HIGH" -> "Act promptly: stop interacting, secure accounts/credentials, preserve URLs and screenshots before blocking, and contact the listed cyber desk."
      else -> "Low urgency: review the message, preserve evidence if suspicious, and avoid clicking links or sharing credentials."
    }
    val explanations = indicators.map { indicator ->
      when {
        indicator.contains("phishing", true) || indicator.contains("link", true) || indicator.contains("OTP", true) ->
          "$indicator — these are common credential-theft or payment-fraud lures; never share OTP/PIN or open unverified links."
        indicator.contains("extortion", true) || indicator.contains("blackmail", true) || indicator.contains("media", true) ->
          "$indicator — extortion and media-leak threats are coercion patterns; paying usually escalates demands."
        indicator.contains("impersonation", true) || indicator.contains("fake", true) || indicator.contains("identity", true) ->
          "$indicator — impersonation/fake profiles misuse identity or photos; document the exact profile URL/ID."
        indicator.contains("harassment", true) || indicator.contains("doxing", true) || indicator.contains("stalking", true) ->
          "$indicator — repeated harassment/doxing may indicate stalking or targeted abuse; preserve chats and seek protection if physically threatened."
        else -> "$indicator — matched a deterministic cyber-safety signal."
      }
    }

    return CyberThreatAssessment(
      detectedCategories = categories.toList(),
      matchedIndicators = indicators,
      immediateActions = actions.toList(),
      preservationChecklist = checklist,
      recommendedContacts = contacts.toList(),
      evidencePacketSummary = packet,
      transparentMethodology = "Deterministic keyword and user-signal checklist across phishing, extortion, impersonation, and harassment. No unverified risk score is computed.",
      urgencyLevel = urgency,
      urgencyGuidance = urgencyGuidance,
      indicatorExplanations = explanations
    )
  }

  // ---------------------------------------------------------------------------
  // 3. Non-Blocking Incident Classification & SOS Summary Assistant
  // ---------------------------------------------------------------------------

  enum class IncidentSituation(val labelEn: String, val labelBn: String) {
    UNSAFE_RIDE("Unsafe ride / transit", "অনিরাপদ যাত্রা / যানবাহন"),
    BEING_FOLLOWED("Being followed / stalked", "পিছু নেওয়া / অনুসরণ"),
    HARASSMENT_OR_ASSAULT("Harassment, assault or robbery", "হয়রানি, হামলা বা ছিনতাই"),
    MEDICAL_EMERGENCY("Medical / injury aid", "চিকিৎসা বা আঘাত"),
    CHECKIN_MISSED("Missed safety check-in", "চেক-ইন মিস হয়েছে"),
    CYBER_EXTORTION("Cyber blackmail / threat", "সাইবার ব্ল্যাকমেইল / হুমকি"),
    ROAD_ACCIDENT("Road accident / crash", "সড়ক দুর্ঘটনা"),
    FIRE_OR_DISASTER("Fire / flood / disaster", "আগুন / বন্যা / দুর্যোগ"),
    OTHER_DANGER("Other dangerous situation", "অন্যান্য বিপদ")
  }

  enum class IncidentCategory(val labelEn: String, val labelBn: String) {
    TRANSIT_INCIDENT("Transit / Ride Safety", "যাত্রা ও পরিবহন"),
    STREET_SAFETY_THREAT("Street Safety / Harassment", "রাস্তায় নিরাপত্তা / হয়রানি"),
    CHECKIN_TIMEOUT("Check-in / Overdue Trip", "চেক-ইন সময়সীমা"),
    ACOUSTIC_DISTRESS("Acoustic Distress Review", "শব্দ-ভিত্তিক সতর্কতা"),
    MEDICAL_ASSISTANCE("Medical / First Aid", "প্রাথমিক চিকিৎসা"),
    CYBER_ESCALATION("Cyber Threat Escalation", "সাইবার হুমকি"),
    ENVIRONMENTAL_DISASTER("Fire / Flood / Disaster", "আগুন / বন্যা / দুর্যোগ"),
    ROAD_ACCIDENT("Road Accident / Crash", "সড়ক দুর্ঘটনা"),
    GENERAL_SOS("Manual SOS Assistance", "জরুরি SOS সহায়তা")
  }

  enum class IncidentDomain(val labelEn: String, val labelBn: String) {
    MEDICAL("Medical", "চিকিৎসা"),
    PHYSICAL("Physical", "শারীরিক নিরাপত্তা"),
    ENVIRONMENTAL("Environmental", "পরিবেশ ও দুর্যোগ"),
    ROAD("Road", "সড়ক"),
    CYBER("Cyber", "সাইবার")
  }

  data class IncidentClassificationResult(
    val domain: IncidentDomain,
    val domainLabelEn: String,
    val domainLabelBn: String,
    val matchedSignals: List<String>,
    val transparentReasoning: String
  )

  private val domainKeywords: Map<IncidentDomain, List<String>> = mapOf(
    IncidentDomain.MEDICAL to listOf(
      "bleed", "bleeding", "blood", "burn", "faint", "unconscious", "injured", "injury",
      "ambulance", "fracture", "broken bone", "heart attack", "breath", "medicine", "medical",
      "pregnant", "overdose", "seizure", "আঘাত", "রক্ত", "চিকিৎসা", "অসুস্থ", "অ্যাম্বুলেন্স", "ঔষধ"
    ),
    IncidentDomain.ENVIRONMENTAL to listOf(
      "fire", "smoke", "flame", "flood", "waterlogging", "cyclone", "storm", "earthquake",
      "disaster", "collapse", "landslide", "lightning", "gas leak", "আগুন", "ধোঁয়া", "বন্যা",
      "ঘূর্ণিঝড়", "ভূমিকম্প", "দুর্যোগ", "ধস", "বজ্রপাত"
    ),
    IncidentDomain.CYBER to listOf(
      "blackmail", "phishing", "leak", "cyber", "otp", "hack", "scam", "fraud", "fake id",
      "extort", "sextortion", "dox", "bkash", "nagad", "rocket", "pin", "password", "edited photo",
      "ব্ল্যাকমেইল", "ফিশিং", "প্রতারণা", "হ্যাক", "ফেক আইডি", "হয়রানি"
    ),
    IncidentDomain.ROAD to listOf(
      "accident", "crash", "collision", "road", "highway", "vehicle", "bus", "truck", "car",
      "cng", "rickshaw", "hit by", "breakdown", "flat tire", "overheat", "traffic",
      "দুর্ঘটনা", "ধাক্কা", "সড়ক", "রাস্তা", "যানবাহন", "গাড়ি", "বাস", "রিকশা", "সিএনজি"
    ),
    IncidentDomain.PHYSICAL to listOf(
      "follow", "stalk", "harass", "threat", "assault", "robbery", "snatch", "attack", "rape",
      "kidnap", "abduct", "weapon", "knife", "gun", "hit", "punch", "fight", "danger",
      "পিছু", "হুমকি", "হয়রানি", "হামলা", "ছিনতাই", "মারধর", "অপহরণ", "অস্ত্র", "বিপদ"
    )
  )

  /**
   * Automatic deterministic classification of an incoming report into one of five
   * response domains (Medical, Physical, Environmental, Road, Cyber). Transparent
   * keyword/situation reasoning is returned with every result.
   */
  fun classifyIncident(input: IncidentContextInput): IncidentClassificationResult {
    val text = "${input.userNote} ${input.selectedSituation?.labelEn.orEmpty()} ${input.selectedSituation?.labelBn.orEmpty()}".lowercase(Locale.US)
    val matchedByDomain = linkedMapOf<IncidentDomain, MutableList<String>>()
    domainKeywords.forEach { (domain, keywords) ->
      val hits = keywords.filter { text.contains(it) }.toMutableList()
      if (hits.isNotEmpty()) matchedByDomain[domain] = hits
    }

    val situationDomain = when (input.selectedSituation) {
      IncidentSituation.MEDICAL_EMERGENCY -> IncidentDomain.MEDICAL
      IncidentSituation.FIRE_OR_DISASTER -> IncidentDomain.ENVIRONMENTAL
      IncidentSituation.CYBER_EXTORTION -> IncidentDomain.CYBER
      IncidentSituation.UNSAFE_RIDE, IncidentSituation.ROAD_ACCIDENT -> IncidentDomain.ROAD
      IncidentSituation.BEING_FOLLOWED, IncidentSituation.HARASSMENT_OR_ASSAULT,
      IncidentSituation.CHECKIN_MISSED, IncidentSituation.OTHER_DANGER -> IncidentDomain.PHYSICAL
      null -> null
    }
    val triggerDomain = when (input.triggerType) {
      TriggerType.SAFETY_CHECK_TIMEOUT -> IncidentDomain.PHYSICAL
      TriggerType.JOURNEY_DEVIATION -> IncidentDomain.ROAD
      else -> null
    }

    val scores = IncidentDomain.entries.associateWith { domain ->
      val keywordScore = matchedByDomain[domain]?.size ?: 0
      val situationBonus = if (situationDomain == domain) 2.0 else 0.0
      val triggerBonus = if (triggerDomain == domain) 1.0 else 0.0
      keywordScore + situationBonus + triggerBonus
    }
    val best = scores.entries.filter { it.value > 0.0 }
      .sortedWith(compareByDescending<Map.Entry<IncidentDomain, Double>> { it.value }
        .thenBy { IncidentDomain.entries.indexOf(it.key) })
      .firstOrNull()?.key
      ?: IncidentDomain.PHYSICAL

    val signals = linkedSetOf<String>()
    matchedByDomain[best]?.take(5)?.forEach { signals += "keyword: $it" }
    if (situationDomain == best && input.selectedSituation != null) {
      signals += "selected situation: ${input.selectedSituation.labelEn}"
    }
    if (triggerDomain == best) signals += "trigger: ${input.triggerType.name}"
    if (signals.isEmpty()) signals += "no specific domain keywords; general physical-safety default"

    val reasoning = "Deterministic 5-domain classifier matched ${signals.joinToString("; ")} for ${best.labelEn}. " +
      "Classification is advisory and never blocks, delays, or suppresses SOS."
    return IncidentClassificationResult(
      domain = best,
      domainLabelEn = best.labelEn,
      domainLabelBn = best.labelBn,
      matchedSignals = signals.toList(),
      transparentReasoning = reasoning
    )
  }

  data class IncidentContextInput(
    val triggerType: TriggerType = TriggerType.SOS_BUTTON,
    val selectedSituation: IncidentSituation? = null,
    val userNote: String = "",
    val location: GeoLocation? = null,
    val activeJourneySummary: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
  )

  data class IncidentSummaryResult(
    val category: IncidentCategory,
    val categoryLabel: String,
    val conciseSmsSummary: String,
    val detailedSummary: String,
    val suggestedGuidanceIds: List<String>,
    val transparentBasis: String,
    val domain: IncidentDomain = IncidentDomain.PHYSICAL,
    val domainLabel: String = IncidentDomain.PHYSICAL.labelEn,
    val domainSignals: List<String> = emptyList()
  )

  fun classifyAndSummarizeIncident(input: IncidentContextInput): IncidentSummaryResult {
    val noteLower = input.userNote.lowercase(Locale.US)
    val classification = classifyIncident(input)

    val (category, basis) = when {
      input.selectedSituation == IncidentSituation.UNSAFE_RIDE ||
        noteLower.containsAny("rickshaw", "cng", "bus", "uber", "pathao", "driver", "plate", "রিকশা", "সিএনজি") ->
        IncidentCategory.TRANSIT_INCIDENT to "Situation tag or transit keywords matched"

      input.selectedSituation == IncidentSituation.MEDICAL_EMERGENCY ||
        noteLower.containsAny("bleed", "burn", "faint", "injured", "pepper", "ambulance", "আঘাত", "রক্ত", "চিকিৎসা") ->
        IncidentCategory.MEDICAL_ASSISTANCE to "Situation tag or medical keywords matched"

      input.selectedSituation == IncidentSituation.CYBER_EXTORTION ||
        noteLower.containsAny("blackmail", "phishing", "leak", "cyber", "ব্ল্যাকমেইল", "ফিশিং") ->
        IncidentCategory.CYBER_ESCALATION to "Situation tag or cyber threat keywords matched"

      input.selectedSituation == IncidentSituation.CHECKIN_MISSED ||
        input.triggerType == TriggerType.SAFETY_CHECK_TIMEOUT ||
        input.triggerType == TriggerType.JOURNEY_DEVIATION ->
        IncidentCategory.CHECKIN_TIMEOUT to "Trigger type (${input.triggerType.name}) or missed check-in tag"

      input.selectedSituation == IncidentSituation.FIRE_OR_DISASTER ||
        noteLower.containsAny("fire", "flood", "cyclone", "disaster", "earthquake", "smoke", "আগুন", "বন্যা", "ঘূর্ণিঝড়", "ভূমিকম্প") ->
        IncidentCategory.ENVIRONMENTAL_DISASTER to "Situation tag or fire/disaster keywords matched"

      input.selectedSituation == IncidentSituation.ROAD_ACCIDENT ||
        noteLower.containsAny("accident", "crash", "collision", "road accident", "hit by", "দুর্ঘটনা", "ধাক্কা") ->
        IncidentCategory.ROAD_ACCIDENT to "Situation tag or road-accident keywords matched"

      input.selectedSituation == IncidentSituation.BEING_FOLLOWED ||
        input.selectedSituation == IncidentSituation.HARASSMENT_OR_ASSAULT ||
        input.selectedSituation == IncidentSituation.OTHER_DANGER ||
        noteLower.containsAny("follow", "stalk", "harass", "threat", "assault", "robbery", "snatch", "পিছু", "হুমকি", "হামলা", "ছিনতাই") ->
        IncidentCategory.STREET_SAFETY_THREAT to "Situation tag or street-safety keywords matched"

      noteLower.containsAny("scream", "yamnet", "acoustic") ->
        IncidentCategory.ACOUSTIC_DISTRESS to "Acoustic review context"

      else ->
        IncidentCategory.GENERAL_SOS to "Manual SOS trigger (${input.triggerType.name})"
    }

    val locText = input.location?.takeIf { it.isAvailable }?.let {
      "${it.addressName} (${String.format(Locale.US, "%.5f,%.5f", it.latitude, it.longitude)})"
    } ?: "Location unavailable"

    val conciseSms = buildString {
      append("[${category.labelEn}]")
      input.activeJourneySummary?.takeIf { it.isNotBlank() }?.let { append(" Trip: $it.") }
      input.userNote.trim().takeIf { it.isNotBlank() }?.let { append(" ${it.take(90)}") }
    }.trim()

    val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(input.timestampMillis))
    val detailed = buildString {
      appendLine("Incident Type: ${category.labelEn} (${category.labelBn})")
      appendLine("Response Domain: ${classification.domain.labelEn} (${classification.domain.labelBn})")
      appendLine("Time: $formattedTime")
      appendLine("Trigger: ${input.triggerType.name}")
      appendLine("Location: $locText")
      input.activeJourneySummary?.takeIf { it.isNotBlank() }?.let { appendLine("Active Trip: $it") }
      input.userNote.trim().takeIf { it.isNotBlank() }?.let { appendLine("User Note: $it") }
      appendLine("Classification Basis: $basis")
      appendLine("Domain Signals: ${classification.matchedSignals.joinToString("; ")}")
      append("Advisory Note: Helper summary only — does not delay or control SOS dispatch.")
    }

    val guidanceIds = when (category) {
      IncidentCategory.TRANSIT_INCIDENT -> listOf("tip_1", "tip_4")
      IncidentCategory.STREET_SAFETY_THREAT -> listOf("tip_4", "tip_2")
      IncidentCategory.MEDICAL_ASSISTANCE -> listOf("tip_5")
      IncidentCategory.CYBER_ESCALATION -> listOf("tip_3")
      IncidentCategory.ENVIRONMENTAL_DISASTER -> listOf("tip_4", "tip_5")
      IncidentCategory.ROAD_ACCIDENT -> listOf("tip_1", "tip_5")
      else -> listOf("tip_2", "tip_4")
    }

    return IncidentSummaryResult(
      category = category,
      categoryLabel = category.labelEn,
      conciseSmsSummary = conciseSms,
      detailedSummary = detailed,
      suggestedGuidanceIds = guidanceIds,
      transparentBasis = basis,
      domain = classification.domain,
      domainLabel = classification.domain.labelEn,
      domainSignals = classification.matchedSignals
    )
  }

  // ---------------------------------------------------------------------------
  // 4. AI Bangla Distress Phrase Detection (alongside YAMNet acoustic triage)
  // ---------------------------------------------------------------------------

  data class DistressPhrase(val text: String, val language: String, val meaningEn: String, val meaningBn: String)
  data class DistressDetectionResult(
    val isDistressDetected: Boolean,
    val matchedPhrases: List<DistressPhrase>,
    val confidence: Float,
    val explanation: String,
    val requiresConfirmation: Boolean = true,
    val canAutoTriggerSos: Boolean = false
  )

  val DEFAULT_DISTRESS_PHRASES: List<DistressPhrase> = listOf(
    DistressPhrase("বাঁচাও", "Bangla", "Save me / help", "বাঁচাও"),
    DistressPhrase("বাচাও", "Bangla (phonetic)", "Save me / help", "বাঁচাও"),
    DistressPhrase("সাহায্য করুন", "Bangla", "Please help me", "সাহায্য করুন"),
    DistressPhrase("আমাকে ছাড়ো", "Bangla", "Let me go", "আমাকে ছাড়ো"),
    DistressPhrase("আমাকে ছাড়ো", "Bangla", "Let me go", "আমাকে ছাড়ো"),
    DistressPhrase("মদদ করুন", "Bangla", "Please help", "মদদ করুন"),
    DistressPhrase("bachao", "Banglish", "Save me", "বাঁচাও"),
    DistressPhrase("bachao amake", "Banglish", "Save me", "বাঁচাও"),
    DistressPhrase("amake chharo", "Banglish", "Let me go", "আমাকে ছাড়ো"),
    DistressPhrase("sahajjo korun", "Banglish", "Please help", "সাহায্য করুন"),
    DistressPhrase("help me", "English", "Request for help", "সাহায্য করুন"),
    DistressPhrase("save me", "English", "Request to be saved", "বাঁচাও")
  )

  /**
   * Recognises selected Bangla, Banglish, and English distress phrases in a
   * transcript or text sample. Any detection only offers a discreet SOS
   * confirmation — it never triggers or delays an SOS automatically.
   */
  fun detectDistressPhrases(
    input: String,
    extraPhrases: List<String> = emptyList()
  ): DistressDetectionResult {
    val normalized = input.lowercase(Locale.US)
    val candidates = DEFAULT_DISTRESS_PHRASES + extraPhrases
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .map { DistressPhrase(it, "User selected", "User-selected distress phrase", it) }
    val matched = candidates.filter { phrase ->
      val key = phrase.text.lowercase(Locale.US).trim()
      key.isNotEmpty() && normalized.contains(key)
    }.distinctBy { it.text.lowercase(Locale.US) }

    val detected = matched.isNotEmpty()
    val confidence = when {
      matched.size >= 2 -> 0.95f
      detected -> 0.8f
      else -> 0f
    }
    return DistressDetectionResult(
      isDistressDetected = detected,
      matchedPhrases = matched,
      confidence = confidence,
      explanation = if (detected) {
        "Matched distress phrase(s): ${matched.joinToString(", ") { it.text }}. This is a text pattern match, not proof of danger. Confirm discreetly before opening SOS."
      } else {
        "No selected Bangla/Banglish/English distress phrase matched. Sound or text analysis cannot establish safety or danger."
      },
      requiresConfirmation = true,
      canAutoTriggerSos = false
    )
  }

  // ---------------------------------------------------------------------------
  // 5. AI Emergency Voice-to-Report
  // ---------------------------------------------------------------------------

  fun buildVoiceIncidentReport(
    transcript: String,
    location: GeoLocation? = null,
    timestampMillis: Long = System.currentTimeMillis()
  ): VoiceIncidentReport {
    val clean = transcript.trim().replace(Regex("\\s+"), " ")
    val context = IncidentContextInput(userNote = clean, location = location, timestampMillis = timestampMillis)
    val summary = classifyAndSummarizeIncident(context)
    val classification = classifyIncident(context)
    val lower = clean.lowercase(Locale.US)

    val locationText = location?.takeIf { it.isAvailable }?.let {
      "${it.addressName} (${String.format(Locale.US, "%.5f,%.5f", it.latitude, it.longitude)})"
    } ?: Regex("(?:at|near|in|on|beside|opposite|আছে|কাছে)\\s+([A-Za-z\u0980-\u09FF0-9 ,.-]{3,40})")
      .find(clean)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
      ?: "Location not stated — add landmark or share GPS"

    val involved = linkedSetOf<String>()
    Regex("\\b(\\d{4,})\\b").findAll(clean).forEach { involved += "Number/plate mentioned: ${it.groupValues[1]}" }
    if (Regex("\\b(driver|rickshaw|rickshawpuller|bus|cng|car|truck|bike|motorcycle|van)\\b").containsMatchIn(lower)) {
      involved += "Vehicle/driver context mentioned"
    }
    if (Regex("\\b(man|men|boy|boys|person|group|stranger|attacker)\\b").containsMatchIn(lower)) {
      involved += "Suspect/person description mentioned"
    }
    if (Regex("\\b(knife|gun|weapon|rod|stick|acid)\\b").containsMatchIn(lower)) {
      involved += "Possible weapon mentioned"
    }
    if (Regex("\\b(\\d{1,2})\\s*(people|persons|men|boys|girls|friends)\\b").containsMatchIn(lower)) {
      involved += "Group size mentioned: ${Regex("\\b(\\d{1,2})\\s*(?:people|persons|men|boys|girls|friends)\\b").find(lower)?.groupValues?.get(1)}"
    }
    if (involved.isEmpty()) involved += "No specific person/vehicle identifiers stated"

    val actions = when (classification.domain) {
      IncidentDomain.MEDICAL -> listOf("Call 999 for ambulance if serious injury or breathing trouble", "Apply safe first-aid guidance from the reviewed guides", "Notify an emergency contact with this report")
      IncidentDomain.ENVIRONMENTAL -> listOf("Move to a safe distance from fire/water/structural risk", "Call 999 or Fire Service if life or property is threatened", "Follow official disaster advisories and share this report")
      IncidentDomain.CYBER -> listOf("Preserve screenshots/links and do not delete chats", "Do not share OTP/PIN or pay extortion demands", "Contact PCSW 01320000888 or CID Cyber Centre")
      IncidentDomain.ROAD -> listOf("Move to the roadside safely and warn oncoming traffic if possible", "Call 999 / Highway Police and request ambulance if injured", "Share location and vehicle details with trusted contacts")
      IncidentDomain.PHYSICAL -> listOf("Move toward a crowded, well-lit, or open place if safe", "Call 999 if immediate danger and share location", "Notify trusted contacts with this structured summary")
    }

    val formatted = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestampMillis))
    val summaryLine = if (clean.isBlank()) "No transcript provided" else clean.take(160)
    val reportText = buildString {
      appendLine("RAMISA VOICE-TO-INCIDENT REPORT")
      appendLine("Time: $formatted")
      appendLine("Category: ${summary.category.labelEn} (${summary.category.labelBn})")
      appendLine("Domain: ${classification.domain.labelEn} (${classification.domain.labelBn})")
      appendLine("Location: $locationText")
      appendLine("Summary: $summaryLine")
      appendLine("Transcript: ${clean.ifBlank { "[empty]" }}")
      appendLine("Involved Details:")
      involved.forEach { appendLine("- $it") }
      appendLine("Recommended Actions:")
      actions.forEach { appendLine("- $it") }
      appendLine("Classification Basis: ${summary.transparentBasis}")
      append("Note: Draft report only. Review and edit before attaching to an SOS or sharing.")
    }.trimEnd()

    return VoiceIncidentReport(
      transcript = clean,
      categoryEn = summary.category.labelEn,
      categoryBn = summary.category.labelBn,
      domainName = classification.domain.labelEn,
      summary = summaryLine,
      locationText = locationText,
      timestampMillis = timestampMillis,
      formattedTime = formatted,
      involvedDetails = involved.toList(),
      recommendedActions = actions,
      reportText = reportText
    )
  }

  // ---------------------------------------------------------------------------
  // 6. AI Multimodal Hazard Detection (deterministic on-device fallback)
  // ---------------------------------------------------------------------------

  fun analyzeHazardImageFallback(
    visualTags: List<String> = emptyList(),
    averageColorHex: String? = null,
    brightness: Float? = null,
    hintText: String = "",
    fileName: String = ""
  ): MultimodalHazardResult {
    val combined = (visualTags + hintText + fileName).joinToString(" ").lowercase(Locale.US)
    val indicators = mutableListOf<String>()

    fun hasAny(vararg tokens: String) = tokens.any { combined.contains(it) }

    var category = HazardCategory.OTHER
    var confidence = 0.35f
    var title = "Unclear public hazard"
    var observation = "Photo flagged for human review. Describe the visible hazard before submitting."

    when {
      hasAny("fire", "smoke", "flame", "burn", "আগুন", "ধোঁয়া") -> {
        category = HazardCategory.FIRE_HAZARD
        confidence = 0.9f
        title = "Possible fire or smoke hazard"
        observation = "Photo/visual tags indicate possible fire or smoke. Keep a safe distance and call 999/Fire Service if active."
        indicators += "Fire/smoke visual tag or hint matched"
      }
      hasAny("flood", "water", "waterlog", "rain", "submerged", "বন্যা", "পানি", "জল") -> {
        category = HazardCategory.FLOOD_DISASTER
        confidence = 0.88f
        title = "Possible flood or waterlogging"
        observation = "Photo/visual tags indicate standing or flowing water. Avoid submerged roads/open drains and follow disaster advisories."
        indicators += "Flood/water visual tag or hint matched"
      }
      hasAny("pothole", "crack", "broken road", "road damage", "footpath", "open manhole", "manhole", "রাস্তা", "গর্ত") -> {
        category = HazardCategory.DANGEROUS_ROAD
        confidence = 0.85f
        title = "Possible dangerous road or footpath damage"
        observation = "Photo/visual tags indicate road/footpath damage or an open hazard. Warn pedestrians and report to local authority."
        indicators += "Road/footpath damage visual tag matched"
      }
      hasAny("garbage", "trash", "streetlight", "street light", "wire", "electric", "construction", "debris", "infrastructure", "বাতি", "আবর্জনা") -> {
        category = HazardCategory.INFRASTRUCTURE
        confidence = 0.8f
        title = "Possible infrastructure hazard"
        observation = "Photo/visual tags indicate a broken streetlight, exposed wiring, debris, or another infrastructure problem. Keep clear and report."
        indicators += "Infrastructure visual tag matched"
      }
      hasAny("dark", "unlit", "lighting", "night", "অন্ধকার") -> {
        category = HazardCategory.POOR_LIGHTING
        confidence = 0.78f
        title = "Possible poor lighting area"
        observation = "Photo/visual tags indicate dark or unlit conditions. Note exact spot and time for a time-limited lighting report."
        indicators += "Low-lighting visual tag matched"
      }
      hasAny("harass", "stalking", "threat", "group", "হয়রানি") -> {
        category = HazardCategory.HARASSMENT_REPORTED
        confidence = 0.7f
        title = "Possible harassment context"
        observation = "Visual tags indicate a possible harassment context. Only report factual observations; call 999 if anyone is in immediate danger."
        indicators += "Harassment context tag matched"
      }
    }

    if (indicators.isEmpty()) {
      // Deterministic color/brightness heuristic fallback.
      val hex = averageColorHex?.removePrefix("#")?.takeIf { it.length >= 6 }
      val r = hex?.substring(0, 2)?.toIntOrNull(16) ?: -1
      val g = hex?.substring(2, 4)?.toIntOrNull(16) ?: -1
      val b = hex?.substring(4, 6)?.toIntOrNull(16) ?: -1
      if (r >= 0 && g >= 0 && b >= 0) {
        val warm = r > 150 && r > g + 35 && r > b + 60
        val coolBlue = b > 130 && b > r + 30 && g > 90
        if (warm) {
          category = HazardCategory.FIRE_HAZARD
          confidence = 0.45f
          title = "Warm-toned image — possible fire/smoke (low confidence)"
          observation = "Dominant orange/red tones detected by the offline heuristic. Human review required; add visual tags or description."
          indicators += "Color heuristic: dominant warm orange/red tone"
        } else if (coolBlue && (brightness == null || brightness < 0.55f)) {
          category = HazardCategory.FLOOD_DISASTER
          confidence = 0.4f
          title = "Cool blue/grey image — possible flood/water (low confidence)"
          observation = "Dominant cool tones detected by the offline heuristic. Human review required; add visual tags or description."
          indicators += "Color heuristic: dominant cool blue/grey tone"
        }
      }
      if (brightness != null && brightness < 0.2f) {
        category = HazardCategory.POOR_LIGHTING
        confidence = 0.42f
        title = "Very dark photo — possible poor lighting (low confidence)"
        observation = "Image is very dark (average brightness ${String.format(Locale.US, "%.2f", brightness)}). Human review required."
        indicators += "Brightness heuristic: very dark image"
      }
      if (indicators.isEmpty()) {
        indicators += "No reliable visual signal; requires manual description"
      }
    }

    return MultimodalHazardResult(
      detectedCategory = category,
      hazardLabelEn = category.labelEn,
      hazardLabelBn = category.labelBn,
      confidence = confidence,
      indicators = indicators,
      suggestedTitle = title,
      suggestedObservation = observation,
      suggestedArea = if (hintText.isNotBlank()) hintText.trim().take(40) else "",
      suggestedTtlHours = when (category) {
        HazardCategory.FIRE_HAZARD, HazardCategory.FLOOD_DISASTER -> 6
        HazardCategory.DANGEROUS_ROAD, HazardCategory.INFRASTRUCTURE -> 48
        else -> 24
      },
      requiresHumanReview = true,
      methodology = "Deterministic offline on-device visual tag / color / brightness heuristic fallback. No cloud model or API key is required; result requires human confirmation."
    )
  }

  // ---------------------------------------------------------------------------
  // 7. AI Emergency Assistant — Verified Retrieval-Augmented Generation (RAG)
  // ---------------------------------------------------------------------------

  val VERIFIED_EMERGENCY_KNOWLEDGE: List<VerifiedKnowledgeEntry> = listOf(
    VerifiedKnowledgeEntry(
      id = "vk_fire",
      titleEn = "Fire & Smoke Emergency",
      titleBn = "আগুন ও ধোঁয়ার জরুরি করণীয়",
      source = "Bangladesh Fire Service & Civil Defence / National Emergency Service 999",
      sourceUrl = "https://firebangladesh.gov.bd/",
      keywords = listOf("fire", "smoke", "flame", "burn", "আগুন", "ধোঁয়া", "ফায়ার"),
      stepsEn = listOf(
        "Raise the alarm and evacuate immediately through stairs — never use a lift.",
        "Stay low under smoke, cover nose/mouth with a cloth, and help children/elderly only if safe.",
        "Call 999 (Fire Service) once you are in a safe place and give the exact building/landmark.",
        "Do not re-enter for belongings; if clothes catch fire: stop, drop, and roll."
      ),
      stepsBn = listOf(
        "সতর্কবার্তা দিন এবং সিঁড়ি দিয়ে দ্রুত বেরিয়ে আসুন — লিফট ব্যবহার করবেন না।",
        "ধোঁয়ার নিচে নিচু হয়ে চলুন, নাক-মুখ কাপড়ে ঢাকুন; নিরাপদ হলে শিশু ও বয়স্কদের সাহায্য করুন।",
        "নিরাপদ স্থানে গিয়ে ৯৯৯ (ফায়ার সার্ভিস)-এ কল দিয়ে সঠিক ঠিকানা জানান।",
        "জিনিসের জন্য আবার ভেতরে যাবেন না; কাপড়ে আগুন লাগলে থামুন, শুয়ে পড়ুন ও গড়াগড়ি দিন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_flood",
      titleEn = "Flood & Cyclone Safety",
      titleBn = "বন্যা ও ঘূর্ণিঝড় নিরাপত্তা",
      source = "Bangladesh Meteorological Department / Flood Forecasting & Warning Centre",
      sourceUrl = "https://ffwc.gov.bd/",
      keywords = listOf("flood", "water", "waterlogging", "cyclone", "storm", "বন্যা", "জল", "ঘূর্ণিঝড়", "ঝড়", "আশ্রয়"),
      stepsEn = listOf(
        "Move to a designated cyclone shelter or a safe high floor before water rises.",
        "Avoid walking or driving through moving flood water; open drains and live wires may be hidden.",
        "Turn off electricity/gas at the mains if safe and take dry food, drinking water, and medicines.",
        "Listen to official BMD/FFWC advisories and keep your phone charged/power bank ready."
      ),
      stepsBn = listOf(
        "পানি বাড়ার আগে নির্ধারিত আশ্রয়কেন্দ্র বা নিরাপদ উঁচু জায়গায় যান।",
        "বহমান বন্যায় হাঁটা বা গাড়ি চালাবেন না; খোলা ড্রেন ও বৈদ্যুতিক তার লুকিয়ে থাকতে পারে।",
        "নিরাপদ হলে মেইন সুইচ থেকে বিদ্যুৎ/গ্যাস বন্ধ করুন; শুকনো খাবার, পানি ও ঔষধ নিন।",
        "বিএমডি/এফএফডব্লিউসি-র সরকারি সতর্কতা শুনুন এবং ফোন চার্জ/পাওয়ার ব্যাংক প্রস্তুত রাখুন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_bleeding",
      titleEn = "Severe Bleeding & Injury First Aid",
      titleBn = "তীব্র রক্তক্ষরণ ও আঘাতে প্রাথমিক চিকিৎসা",
      source = "Directorate General of Health Services (DGHS) / reviewed First Aid guidance",
      sourceUrl = "https://dghs.gov.bd/",
      keywords = listOf("bleed", "bleeding", "cut", "wound", "injury", "injured", "blood", "রক্ত", "রক্তক্ষরণ", "আঘাত", "কাটা"),
      stepsEn = listOf(
        "Call 999 for an ambulance for heavy bleeding, deep wounds, or shock.",
        "Apply firm direct pressure on the wound with a clean cloth and do not remove it if soaked — add more cloth on top.",
        "Keep the injured person still and warm; raise a bleeding limb if no fracture is suspected.",
        "Do not give food or water if emergency surgery may be needed; monitor breathing."
      ),
      stepsBn = listOf(
        "তীব্র রক্তক্ষরণ, গভীর ক্ষত বা শকে থাকলে ৯৯৯-এ অ্যাম্বুলেন্সের জন্য কল করুন।",
        "পরিষ্কার কাপড় দিয়ে ক্ষতস্থানে টানা চাপ দিন; রক্তে ভিজে গেলে না সরিয়ে উপরে আরও কাপড় দিন।",
        "আহত ব্যক্তিকে স্থির ও উষ্ণ রাখুন; হাড় ভাঙার সন্দেহ না থাকলে রক্তক্ষরণরত অঙ্গ সামান্য উঁচু করুন।",
        "অপারেশন লাগতে পারে এমন অবস্থায় খাবার বা পানি দেবেন না; শ্বাস-প্রশ্বাস লক্ষ্য করুন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_road_accident",
      titleEn = "Road Accident Response",
      titleBn = "সড়ক দুর্ঘটনায় করণীয়",
      source = "Bangladesh Road Transport Authority / National Emergency Service 999",
      sourceUrl = "https://brta.gov.bd/",
      keywords = listOf("accident", "crash", "collision", "road", "highway", "vehicle", "bus", "দুর্ঘটনা", "সড়ক", "ধাক্কা", "গাড়ি"),
      stepsEn = listOf(
        "Call 999 and give the road name, km marker/landmark, number of injured, and vehicle details.",
        "Warn oncoming traffic using hazard lights/triangle only if it is safe to do so.",
        "Do not move an injured person unless there is immediate danger such as fire; keep them still.",
        "Preserve photos of vehicles/plates/location and collect witness contacts."
      ),
      stepsBn = listOf(
        "৯৯৯-এ কল দিয়ে রাস্তার নাম, কী মাইলফলক/ল্যান্ডমার্ক, আহতের সংখ্যা ও গাড়ির তথ্য দিন।",
        "নিরাপদ হলে হ্যাজার্ড লাইট/ট্রায়াঙ্গল দিয়ে পেছন থেকে আসা যানবাহনকে সতর্ক করুন।",
        "আগুনের মতো তাৎক্ষণিক বিপদ না থাকলে আহত ব্যক্তিকে নড়াবেন না; স্থির রাখুন।",
        "গাড়ি/নম্বর প্লেট/স্থানের ছবি সংরক্ষণ করুন এবং প্রত্যক্ষদর্শীর যোগাযোগ সংগ্রহ করুন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_cyber_fraud",
      titleEn = "Cyber Fraud, Phishing & Blackmail",
      titleBn = "সাইবার প্রতারণা, ফিশিং ও ব্ল্যাকমেইল",
      source = "Bangladesh Police Cyber Support for Women (PCSW) / CID Cyber Police Centre",
      sourceUrl = "https://www.police.gov.bd/en/hot_line_number",
      keywords = listOf("cyber", "phishing", "otp", "scam", "fraud", "blackmail", "extortion", "fake", "link", "ফিশিং", "প্রতারণা", "ব্ল্যাকমেইল", "অটিপি"),
      stepsEn = listOf(
        "Never share OTP, PIN, password, or verification codes; do not click suspicious links.",
        "Do not pay extortion demands or delete chats — preserve full screenshots with URL and timestamps.",
        "Call Police Cyber Support for Women (PCSW) at 01320000888 or CID Cyber Police Centre at 01769691522.",
        "Change affected passwords and enable two-factor authentication; report the account in-platform."
      ),
      stepsBn = listOf(
        "ওটিপি, পিন, পাসওয়ার্ড বা ভেরিফিকেশন কোড কখনও শেয়ার করবেন না; সন্দেহজনক লিংকে ক্লিক করবেন না।",
        "ব্ল্যাকমেইলের টাকা দেবেন না বা চ্যাট ডিলিট করবেন না — তারিখ ও লিংকসহ সম্পূর্ণ স্ক্রিনশট রাখুন।",
        "পুলিশ সাইবার সাপোর্ট ফর উইমেন (PCSW): ০১৩২০০০০৮৮৮ অথবা সিআইডি সাইবার সেন্টার: ০১৭৬৯৬৯১৫২২-এ কল করুন।",
        "ক্ষতিগ্রস্ত পাসওয়ার্ড বদলান ও টু-ফ্যাক্টর অথেন্টিকেশন চালু করুন; প্ল্যাটফর্মে অ্যাকাউন্ট রিপোর্ট করুন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_legal_aid",
      titleEn = "Legal Aid, GD & Rights",
      titleBn = "আইনি সহায়তা, জিডি ও অধিকার",
      source = "National Legal Aid Services Organization (NLASO) / Women & Children Repression Prevention Act 2000",
      sourceUrl = "https://nlaso.gov.bd/",
      keywords = listOf("legal", "gd", "general diary", "fir", "police", "court", "law", "16699", "আইন", "জিডি", "মামলা", "আইনি"),
      stepsEn = listOf(
        "Call 16699 (National Legal Aid) toll-free for government legal assistance information.",
        "You can file a General Diary (GD) or FIR at the nearest police station; preserve all evidence.",
        "Contact BLAST (01715220220) or ASK (01724415668) for free legal counseling and shelter referrals.",
        "Keep copies of the GD/FIR receipt and note the officer's name and date."
      ),
      stepsBn = listOf(
        "সরকারি আইনি সহায়তার তথ্যের জন্য বিনামূল্যে ১৬৬৯৯-এ কল করুন।",
        "নিকটস্থ থানায় সাধারণ ডায়েরি (জিডি) বা এফআইআর করা যায়; সব প্রমাণ সংরক্ষণ করুন।",
        "বিনামূল্যে আইনি পরামর্শ ও আশ্রয় রেফারেলের জন্য BLAST (০১৭১৫২২০২২০) বা ASK (০১৭২৪৪১৫৬৬৮)-এ যোগাযোগ করুন।",
        "জিডি/এফআইআরের রসিদের কপি রাখুন এবং কর্মকর্তার নাম ও তারিখ লিখে রাখুন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_missing_child",
      titleEn = "Missing Child or Vulnerable Person",
      titleBn = "নিখোঁজ শিশু বা Vulnerable ব্যক্তি",
      source = "National Emergency Service 999 / Child Helpline 1098",
      sourceUrl = "https://www.police.gov.bd/en/hot_line_number",
      keywords = listOf("missing", "lost", "child", "kid", "abduct", "kidnap", "নিখোঁজ", "শিশু", "হারিয়ে"),
      stepsEn = listOf(
        "Call 999 immediately and Child Helpline 1098 for a missing child — do not wait 24 hours.",
        "File a General Diary/FIR at the nearest police station and share a recent photo and clothing description.",
        "Check nearby transit stops, hospitals, and CCTV points; notify school/guardian network.",
        "Share verified details with trusted contacts and community groups; avoid spreading unverified rumours."
      ),
      stepsBn = listOf(
        "নিখোঁজ শিশুর জন্য দেরি না করে এখনই ৯৯৯ এবং শিশু সহায়তা ১০৯৮-এ কল করুন — ২৪ ঘণ্টা অপেক্ষা করবেন না।",
        "নিকটস্থ থানায় জিডি/এফআইআর করুন এবং সাম্প্রতিক ছবি ও পোশাকের বিবরণ দিন।",
        "কাছের বাসস্টপ, হাসপাতাল ও সিসিটিভি পয়েন্ট চেক করুন; স্কুল/অভিভাবক নেটওয়ার্ককে জানান।",
        "যাচাইকৃত তথ্য বিশ্বস্ত পরিচিতি ও কমিউনিটিতে শেয়ার করুন; গুজব ছড়াবেন না।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_violence_support",
      titleEn = "Violence, Assault & Crisis Support",
      titleBn = "সহিংসতা, হামলা ও সংকট সহায়তা",
      source = "National Helpline 109 / One-Stop Crisis Centre (OCC), Ministry of Women & Children Affairs",
      sourceUrl = "https://mowca.gov.bd/",
      keywords = listOf("assault", "violence", "harass", "stalk", "rape", "abuse", "robbery", "attack", "109", "হামলা", "হয়রানি", "নির্যাতন", "ছিনতাই", "পিছু"),
      stepsEn = listOf(
        "If in immediate danger call 999; for women/child violence support call 109.",
        "Move to a safe, populated, well-lit place or an open shop/pharmacy and alert a trusted contact.",
        "Seek medical care at a hospital One-Stop Crisis Centre (OCC) — treatment and medico-legal support are available.",
        "Preserve evidence and file a GD/FIR; legal aid is available via 16699, BLAST, and ASK."
      ),
      stepsBn = listOf(
        "তাৎক্ষণিক বিপদে ৯৯৯-এ কল করুন; নারী/শিশু নির্যাতনের সহায়তায় ১০৯-এ কল করুন।",
        "নিরাপদ, জনবহুল ও আলোকিত জায়গা বা খোলা দোকান/ফার্মেসিতে যান এবং বিশ্বস্ত কাউকে জানান।",
        "হাসপাতালের ওয়ান-স্টপ ক্রাইসিস সেন্টারে (OCC) চিকিৎসা নিন — চিকিৎসা ও মেডিকো-লিগ্যাল সহায়তা পাওয়া যায়।",
        "প্রমাণ সংরক্ষণ করে জিডি/এফআইআর করুন; ১৬৬৯৯, BLAST ও ASK-এর মাধ্যমে আইনি সহায়তা নিন।"
      ),
      reviewed = "Reviewed 2026-11"
    ),
    VerifiedKnowledgeEntry(
      id = "vk_mental_health",
      titleEn = "Psychological First Aid & Trauma Support",
      titleBn = "মানসিক প্রাথমিক সহায়তা ও ট্রমা সাপোর্ট",
      source = "Kaan Pete Roi / Moner Bondhu / National Institute of Mental Health",
      sourceUrl = "https://www.monerbondhu.com/",
      keywords = listOf("panic", "anxiety", "trauma", "mental", "stress", "counsel", "depress", "suicide", "মন", "উদ্বেগ", "ট্রমা", "পরামর্শ"),
      stepsEn = listOf(
        "Move to a quiet safe space and slow breathing: inhale 4 seconds, hold 4, exhale 4.",
        "Contact a trusted person and tell them where you are; you do not have to face this alone.",
        "Call Kaan Pete Roi (+8809612119911) or Moner Bondhu (+8801776632344) for emotional support.",
        "If there is immediate risk of self-harm or danger, call 999 or go to the nearest hospital emergency."
      ),
      stepsBn = listOf(
        "শান্ত নিরাপদ জায়গায় গিয়ে ধীরে শ্বাস নিন: ৪ সেকেন্ড শ্বাস নিন, ৪ সেকেন্ড ধরে রাখুন, ৪ সেকেন্ডে ছাড়ুন।",
        "বিশ্বস্ত কাউকে আপনার অবস্থান জানান; এই পরিস্থিতি একা সামলাতে হবে না।",
        "মানসিক সহায়তার জন্য কান পেতে রই (+৮৮০৯৬১২১১৯৯১১) বা মনের বন্ধু (+৮৮০১৭৭৬৬৩২৩৪৪)-এ যোগাযোগ করুন।",
        "নিজের বা অন্যের নিরাপত্তায় তাৎক্ষণিক ঝুঁকি থাকলে ৯৯৯-এ কল করুন বা নিকটস্থ হাসপাতালের জরুরি বিভাগে যান।"
      ),
      reviewed = "Reviewed 2026-11"
    )
  )

  fun answerVerifiedEmergencyQuery(query: String, maxEntries: Int = 2): VerifiedRagAnswer {
    val q = query.trim().lowercase(Locale.US)
    val tokens = q.split(Regex("[^a-z0-9\u0980-\u09FF]+")).filter { it.length >= 2 }
    val scored = VERIFIED_EMERGENCY_KNOWLEDGE.map { entry ->
      val haystack = (listOf(entry.titleEn, entry.titleBn, entry.source) + entry.keywords + entry.stepsEn + entry.stepsBn)
        .joinToString(" ").lowercase(Locale.US)
      val keywordHits = entry.keywords.count { rawKw ->
        val kw = rawKw.lowercase(Locale.US)
        val isAsciiWord = kw.all { it in 'a'..'z' || it in '0'..'9' || it == ' ' }
        if (isAsciiWord && kw.length <= 4) {
          Regex("(^|[^a-z0-9])${Regex.escape(kw)}($|[^a-z0-9])").containsMatchIn(q)
        } else {
          q.contains(kw) || (kw.contains(q) && q.length >= 3)
        }
      }
      val tokenHits = tokens.count { token -> haystack.contains(token) }
      Triple(entry, keywordHits, keywordHits * 3 + tokenHits)
    }.filter { it.third > 0 }
    val primaryMatched = scored.filter { it.second > 0 }
    val selected = (if (primaryMatched.isNotEmpty()) primaryMatched else scored)
      .sortedByDescending { it.third }
      .take(maxEntries.coerceAtLeast(1))
      .map { it.first }

    if (selected.isEmpty()) {
      val fallback = "No verified knowledge-base entry closely matched your query, so no unverified claim is generated. " +
        "For immediate danger call 999. Women/child violence support: 109. Child helpline: 1098. Legal aid: 16699. " +
        "Try asking about fire, flood, bleeding, road accident, cyber fraud, legal aid, missing child, or mental health support."
      return VerifiedRagAnswer(
        query = query,
        matchedEntries = emptyList(),
        answerText = fallback,
        citations = listOf(
          "National Emergency Service 999",
          "National Helpline 109 / Child Helpline 1098",
          "National Legal Aid 16699"
        ),
        grounded = false,
        disclaimer = "Verified emergency directory hotlines only. This assistant does not generate unverified medical or legal claims."
      )
    }

    val answer = buildString {
      appendLine("Verified guidance for: ${query.trim()}")
      selected.forEach { entry ->
        appendLine()
        appendLine("${entry.titleEn} (${entry.titleBn})")
        appendLine("Source: ${entry.source} — ${entry.sourceUrl} [${entry.reviewed}]")
        entry.stepsEn.forEachIndexed { i, step -> appendLine("${i + 1}. $step") }
        appendLine("বাংলা:")
        entry.stepsBn.forEachIndexed { i, step -> appendLine("${i + 1}. $step") }
      }
      appendLine()
      append("Only verified knowledge-base entries above were used. For immediate danger call 999.")
    }.trimEnd()

    return VerifiedRagAnswer(
      query = query,
      matchedEntries = selected,
      answerText = answer,
      citations = selected.map { "${it.titleEn} — ${it.source} (${it.sourceUrl})" },
      grounded = true,
      disclaimer = "Answers are retrieved verbatim from the app's reviewed, source-attributed knowledge base. No outside or hallucinated claims are added."
    )
  }

  // ---------------------------------------------------------------------------
  // 8. AI Duplicate Incident Detection (semantic token similarity + proximity)
  // ---------------------------------------------------------------------------

  private val hazardStopWords = setOf(
    "the", "and", "for", "with", "this", "that", "near", "from", "there", "here", "very",
    "are", "was", "were", "has", "have", "had", "into", "onto", "about", "এবং", "এই", "ও", "এর", "একটি"
  )

  private fun hazardTokens(text: String): Set<String> =
    text.lowercase(Locale.US)
      .split(Regex("[^a-z0-9\u0980-\u09FF]+"))
      .filter { it.length >= 2 && it !in hazardStopWords }
      .toSet()

  fun hazardTextSimilarity(textA: String, textB: String): Float {
    val a = hazardTokens(textA)
    val b = hazardTokens(textB)
    if (a.isEmpty() || b.isEmpty()) return 0f
    val intersection = a.intersect(b).size.toFloat()
    val union = a.union(b).size.toFloat()
    val jaccard = intersection / union
    val containment = intersection / minOf(a.size, b.size).toFloat()
    return (jaccard * 0.6f + containment * 0.4f).coerceIn(0f, 1f)
  }

  data class DuplicateHazardMatch(
    val existingReport: HazardReport,
    val textSimilarity: Float,
    val distanceKm: Double,
    val categoryMatches: Boolean,
    val combinedScore: Float,
    val reason: String
  )

  fun findDuplicateHazardReport(
    title: String,
    observation: String,
    category: HazardCategory,
    latitude: Double,
    longitude: Double,
    existing: List<HazardReport>,
    maxDistanceKm: Double = 0.75,
    minTextSimilarity: Float = 0.45f,
    nowMillis: Long = System.currentTimeMillis()
  ): DuplicateHazardMatch? {
    val candidateText = "$title $observation"
    return existing.asSequence()
      .filter { it.isActive(nowMillis) }
      .map { report ->
        val textSim = hazardTextSimilarity(candidateText, "${report.title} ${report.observation}")
        val distance = com.example.data.repository.HazardReportsRepositoryImpl.distanceKm(latitude, longitude, report.latitude, report.longitude)
        val sameCategory = report.category == category
        // Require same category for moderate similarity, or very high text similarity regardless of category.
        val similarityOk = textSim >= minTextSimilarity && (sameCategory || textSim >= 0.75f)
        val distanceOk = distance <= maxDistanceKm || (textSim >= 0.8f && distance <= maxDistanceKm * 2)
        if (similarityOk && distanceOk) {
          val categoryBonus = if (sameCategory) 0.15f else 0f
          val proximityBonus = ((1.0 - (distance / (maxDistanceKm * 2)).coerceIn(0.0, 1.0)) * 0.15).toFloat()
          val score = (textSim * 0.8f + categoryBonus + proximityBonus).coerceIn(0f, 1f)
          DuplicateHazardMatch(
            existingReport = report,
            textSimilarity = textSim,
            distanceKm = distance,
            categoryMatches = sameCategory,
            combinedScore = score,
            reason = "Text similarity ${"%.0f".format(Locale.US, textSim * 100)}% and ${"%.2f".format(Locale.US, distance)} km away" +
              if (sameCategory) " with the same category." else "."
          )
        } else null
      }
      .filterNotNull()
      .maxByOrNull { it.combinedScore }
  }

  // ---------------------------------------------------------------------------
  // 9. AI Evidence Analysis & Organizer
  // ---------------------------------------------------------------------------

  fun structureEvidenceBundle(items: List<EvidenceInput>, nowMillis: Long = System.currentTimeMillis()): EvidenceBundle {
    val structured = items.mapIndexed { index, input ->
      val text = input.extractedText.trim()
      val inferred = classifyIncident(IncidentContextInput(userNote = text)).domain
      val category = when (inferred) {
        IncidentDomain.MEDICAL -> "Medical"
        IncidentDomain.PHYSICAL -> "Physical / Safety"
        IncidentDomain.ENVIRONMENTAL -> "Fire / Disaster"
        IncidentDomain.ROAD -> "Road / Transit"
        IncidentDomain.CYBER -> "Cyber / Fraud"
      }
      val autoTags = linkedSetOf<String>()
      autoTags += input.type.labelEn
      if (text.isNotBlank()) {
        if (Regex("\\b\\d{1,2}:\\d{2}\\b").containsMatchIn(text)) autoTags += "Timestamp mentioned"
        if (Regex("\\b(otp|pin|link|http|bkash|nagad|otp|account)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) autoTags += "Financial/Cyber detail"
        if (Regex("\\b(plate|bus|cng|rickshaw|car|driver)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) autoTags += "Vehicle detail"
        if (Regex("\\b(bleed|injury|hospital|medicine)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) autoTags += "Medical detail"
      }
      if (text.isBlank()) autoTags += "Needs transcription/extraction"
      val tags = (input.tags + autoTags + category).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
      val label = input.label.ifBlank { "${input.type.labelEn} evidence #${index + 1}" }
      val snippet = text.ifBlank { "[No extractable text — review original media]" }.replace(Regex("\\s+"), " ").take(120)
      StructuredEvidenceItem(
        id = input.id.ifBlank { "ev_${index + 1}_${input.capturedAtMillis}" },
        type = input.type,
        label = label,
        extractedText = text,
        capturedAtMillis = input.capturedAtMillis,
        formattedTime = formatEvidenceTime(input.capturedAtMillis),
        category = category,
        tags = tags,
        summaryLine = "${formatEvidenceTime(input.capturedAtMillis)} · ${input.type.labelEn} · $label · $category · $snippet"
      )
    }.sortedBy { it.capturedAtMillis }

    val generatedTime = formatEvidenceTime(nowMillis)
    val bundleText = buildString {
      appendLine("RAMISA STRUCTURED EVIDENCE BUNDLE")
      appendLine("Generated: $generatedTime")
      appendLine("Items: ${structured.size}")
      appendLine("=".repeat(40))
      structured.forEachIndexed { i, item ->
        appendLine("${i + 1}. ${item.label} [${item.type.labelEn}] — ${item.formattedTime}")
        appendLine("   Category: ${item.category}")
        appendLine("   Tags: ${item.tags.joinToString(", ")}")
        appendLine("   Extracted text: ${item.extractedText.ifBlank { "[none]" }}")
        appendLine("   Summary: ${item.summaryLine}")
        appendLine("-".repeat(40))
      }
      appendLine("Note: Review and redact personal information before sharing with authorities or trusted contacts.")
    }.trimEnd()

    return EvidenceBundle(
      items = structured,
      generatedAtMillis = nowMillis,
      shareableText = bundleText,
      suggestedFileName = "ramisa_evidence_${nowMillis}.txt"
    )
  }

  // ---------------------------------------------------------------------------
  // 10. Feature-domain deterministic helpers
  // ---------------------------------------------------------------------------

  data class MedicalEmergencyCard(
    val name: String,
    val phone: String,
    val bloodGroup: String,
    val allergies: String,
    val medications: String,
    val medicalConditions: String,
    val emergencyNote: String,
    val guardianName: String,
    val guardianPhone: String,
    val emergencyContacts: List<EmergencyContact>,
    val shareText: String
  )

  fun buildMedicalEmergencyCard(
    profile: UserProfile,
    contacts: List<EmergencyContact> = emptyList()
  ): MedicalEmergencyCard {
    val activeContacts = contacts.filter { it.smsEnabled || it.callEnabled }
    val share = buildString {
      appendLine("RAMISA MEDICAL EMERGENCY CARD")
      appendLine("Name: ${profile.name.ifBlank { "Not set" }}")
      appendLine("Phone: ${profile.phone.ifBlank { "Not set" }}")
      appendLine("Blood Group: ${profile.bloodGroup.ifBlank { "Unknown" }}")
      appendLine("Allergies: ${profile.allergies.ifBlank { "None recorded" }}")
      appendLine("Medications: ${profile.medications.ifBlank { "None recorded" }}")
      appendLine("Medical Conditions: ${profile.medicalConditions.ifBlank { "None recorded" }}")
      appendLine("Emergency Notes: ${profile.emergencyNote.ifBlank { "None recorded" }}")
      val guardian = listOf(profile.guardianName, profile.guardianPhone).filterNotNull().joinToString(" ")
      appendLine("Guardian: ${guardian.ifBlank { "Not set" }}")
      appendLine("Emergency Contacts:")
      if (activeContacts.isEmpty()) appendLine("- None saved")
      activeContacts.forEach { appendLine("- ${it.name} (${it.relationship.ifBlank { "Contact" }}): ${it.phone}") }
      append("For emergencies in Bangladesh call 999. Show this card to responders.")
    }.trimEnd()
    return MedicalEmergencyCard(
      name = profile.name,
      phone = profile.phone,
      bloodGroup = profile.bloodGroup.ifBlank { "Unknown" },
      allergies = profile.allergies,
      medications = profile.medications,
      medicalConditions = profile.medicalConditions,
      emergencyNote = profile.emergencyNote,
      guardianName = profile.guardianName.orEmpty(),
      guardianPhone = profile.guardianPhone.orEmpty(),
      emergencyContacts = activeContacts,
      shareText = share
    )
  }

  fun buildMissingPersonDocuments(alert: MissingPersonAlert): MissingPersonDocuments {
    val share = buildString {
      appendLine("🚨 MISSING PERSON ALERT — PLEASE SHARE")
      appendLine("Name: ${alert.fullName}")
      if (alert.age.isNotBlank()) appendLine("Age: ${alert.age}")
      if (alert.physicalDescription.isNotBlank()) appendLine("Description: ${alert.physicalDescription}")
      if (alert.clothingDescription.isNotBlank()) appendLine("Last seen wearing: ${alert.clothingDescription}")
      appendLine("Last seen location: ${alert.lastSeenLocation}")
      appendLine("Last seen time: ${alert.lastSeenTime}")
      if (alert.medicalNotes.isNotBlank()) appendLine("Medical notes: ${alert.medicalNotes}")
      if (alert.additionalInfo.isNotBlank()) appendLine("Additional info: ${alert.additionalInfo}")
      if (alert.guardianName.isNotBlank() || alert.guardianPhone.isNotBlank()) {
        appendLine("Guardian contact: ${listOf(alert.guardianName, alert.guardianPhone).filter { it.isNotBlank() }.joinToString(" · ")}")
      }
      appendLine()
      appendLine("If seen, call 999 (National Emergency) or Child Helpline 1098 immediately.")
      append("Share verified information only. Do not approach if it may endanger the person.")
    }.trimEnd()
    val gd = buildString {
      appendLine("APPLICATION FOR GENERAL DIARY (GD) — MISSING PERSON")
      appendLine("To: Officer-in-Charge (OC), [Nearest Police Station], Bangladesh")
      appendLine()
      appendLine("Subject: Report of missing person and request for urgent search assistance.")
      appendLine()
      appendLine("Respectfully, I report that the following person is missing:")
      appendLine("Name: ${alert.fullName}")
      appendLine("Age: ${alert.age.ifBlank { "Not stated" }}")
      appendLine("Physical description: ${alert.physicalDescription.ifBlank { "Not stated" }}")
      appendLine("Clothing at time of disappearance: ${alert.clothingDescription.ifBlank { "Not stated" }}")
      appendLine("Last seen location: ${alert.lastSeenLocation}")
      appendLine("Last seen date/time: ${alert.lastSeenTime}")
      appendLine("Medical/vulnerability notes: ${alert.medicalNotes.ifBlank { "None stated" }}")
      appendLine("Additional information: ${alert.additionalInfo.ifBlank { "None" }}")
      appendLine("Guardian/Reporter: ${alert.guardianName.ifBlank { "[Name]" }} (${alert.guardianPhone.ifBlank { "[Phone]" }})")
      appendLine()
      appendLine("I request that this matter be recorded in the General Diary and the missing person's details be circulated to patrols, hospitals, transit points, and Child Helpline 1098 if applicable.")
      appendLine()
      append("Reporter signature: ____________________    Date: ____________________")
    }.trimEnd()
    return MissingPersonDocuments(
      shareMessage = share,
      gdDraft = gd,
      helplines = listOf("999 — National Emergency", "1098 — Child Helpline", "109 — Women & Children Support")
    )
  }

  val BREAKDOWN_HOTLINES: List<BreakdownHotline> = listOf(
    BreakdownHotline("National Emergency", "জাতীয় জরুরি সেবা", "999", "Police, ambulance, fire service"),
    BreakdownHotline("Highway Police", "হাইওয়ে পুলিশ", "16036", "Roadside and highway assistance"),
    BreakdownHotline("Women & Children Support", "নারী ও শিশু সহায়তা", "109", "Safety support if in danger"),
    BreakdownHotline("BRTA Hotline", "বিআরটিএ হটলাইন", "16107", "Road transport and vehicle service")
  )

  fun buildBreakdownAssistance(
    vehicleDescription: String,
    problemType: String,
    location: GeoLocation? = null,
    note: String = "",
    nowMillis: Long = System.currentTimeMillis()
  ): BreakdownAssistanceBundle {
    val checklist = listOf(
      "Pull over as far from traffic as possible, turn on hazard lights, and set out a reflective triangle if available.",
      "Keep passengers on the safer side of the vehicle, away from the road, especially on highways at night.",
      "Do not stand behind or in front of the vehicle; wear high-visibility clothing if possible.",
      "Share your live location, vehicle details, and problem with a trusted contact before accepting help.",
      "Only accept towing/mechanic assistance from verified providers or official highway police; confirm charges in advance.",
      "Call 999 if anyone is injured or in immediate danger; call Highway Police 16036 for highway assistance."
    )
    val locText = location?.takeIf { it.isAvailable }?.let {
      "${it.addressName} (${String.format(Locale.US, "%.5f,%.5f", it.latitude, it.longitude)}) — https://www.google.com/maps?q=${it.latitude},${it.longitude}"
    } ?: "Location unavailable — enable GPS and send coordinates to your contact."
    val formatted = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nowMillis))
    val share = buildString {
      appendLine("RAMISA VEHICLE BREAKDOWN ASSISTANCE REQUEST")
      appendLine("Time: $formatted")
      appendLine("Vehicle: ${vehicleDescription.ifBlank { "Not specified" }}")
      appendLine("Problem: ${problemType.ifBlank { "Not specified" }}")
      appendLine("Location: $locText")
      if (note.isNotBlank()) appendLine("Note: ${note.trim()}")
      appendLine("Status: Stranded / need roadside help. Please call to confirm.")
      append("Emergency: 999 · Highway Police: 16036")
    }.trimEnd()
    return BreakdownAssistanceBundle(
      vehicleDescription = vehicleDescription.trim(),
      problemType = problemType.trim(),
      safetyChecklist = checklist,
      hotlines = BREAKDOWN_HOTLINES,
      shareMessage = share,
      locationAvailable = location?.isAvailable == true
    )
  }

  fun sampleDisasterAlerts(nowMillis: Long = System.currentTimeMillis()): List<DisasterAlert> {
    val hour = 3_600_000L
    return listOf(
      DisasterAlert(
        id = "alert_fire_dhaka_1",
        type = DisasterType.FIRE,
        severity = AlertSeverity.CRITICAL,
        titleEn = "Fire risk alert — old Dhaka / commercial building safety",
        titleBn = "আগুনের ঝুঁকি সতর্কতা — পুরনো ঢাকা / বাণিজ্যিক ভবন",
        area = "Old Dhaka",
        messageEn = "Offline demo advisory: report smoke or fire immediately, evacuate via stairs, and never re-enter for belongings.",
        messageBn = "অফলাইন ডেমো সতর্কতা: ধোঁয়া বা আগুন দেখলে ৯৯৯-এ জানান, সিঁড়ি দিয়ে বের হন এবং জিনিসের জন্য ভেতরে যাবেন না।",
        issuedAtMillis = nowMillis - 2 * hour,
        expiresAtMillis = nowMillis + 22 * hour,
        source = "Demo advisory based on Bangladesh Fire Service & Civil Defence public guidance",
        checklistEn = listOf("Call 999 / Fire Service", "Evacuate via stairs, never lift", "Stay low under smoke", "Call from a safe place"),
        checklistBn = listOf("৯৯৯ / ফায়ার সার্ভিসে কল করুন", "সিঁড়ি দিয়ে বের হন, লিফট নয়", "ধোঁয়ার নিচে থাকুন", "নিরাপদ স্থান থেকে কল করুন")
      ),
      DisasterAlert(
        id = "alert_flood_sylhet_1",
        type = DisasterType.FLOOD,
        severity = AlertSeverity.WARNING,
        titleEn = "Flood / waterlogging advisory — Sylhet low-lying areas",
        titleBn = "বন্যা / জলাবদ্ধতা সতর্কতা — সিলেটের নিচু এলাকা",
        area = "Sylhet",
        messageEn = "Offline demo advisory: avoid moving water and open drains; move essential items and documents to a higher floor.",
        messageBn = "অফলাইন ডেমো সতর্কতা: চলমান পানি ও খোলা ড্রেন এড়িয়ে চলুন; জরুরি জিনিস ও কাগজপত্র উঁচু জায়গায় রাখুন।",
        issuedAtMillis = nowMillis - 5 * hour,
        expiresAtMillis = nowMillis + 19 * hour,
        source = "Demo advisory based on FFWC / BMD flood monitoring guidance",
        checklistEn = listOf("Move to higher ground/shelter", "Avoid flood water", "Switch off mains if safe", "Keep dry food and water"),
        checklistBn = listOf("উঁচু জায়গা/আশ্রয়কেন্দ্রে যান", "বন্যার পানি এড়ান", "নিরাপদ হলে মেইন সুইচ বন্ধ করুন", "শুকনো খাবার ও পানি রাখুন")
      ),
      DisasterAlert(
        id = "alert_cyclone_cox_1",
        type = DisasterType.CYCLONE,
        severity = AlertSeverity.WARNING,
        titleEn = "Cyclone preparedness watch — Cox's Bazar coast",
        titleBn = "ঘূর্ণিঝড় প্রস্তুতি নজরদারি — কক্সবাজার উপকূল",
        area = "Cox's Bazar",
        messageEn = "Offline demo advisory: coastal residents should identify the nearest cyclone shelter and secure loose items.",
        messageBn = "অফলাইন ডেমো সতর্কতা: উপকূলীয় বাসিন্দারা নিকটস্থ ঘূর্ণিঝড় আশ্রয়কেন্দ্র চিহ্নিত করুন এবং আলগা জিনিস নিরাপদ করুন।",
        issuedAtMillis = nowMillis - 8 * hour,
        expiresAtMillis = nowMillis + 40 * hour,
        source = "Demo advisory based on BMD cyclone warning guidance",
        checklistEn = listOf("Identify nearest cyclone shelter", "Charge phone and keep power bank", "Store water and food", "Follow BMD/999 updates"),
        checklistBn = listOf("নিকটস্থ ঘূর্ণিঝড় আশ্রয়কেন্দ্র খুঁজুন", "ফোন চার্জ ও পাওয়ার ব্যাংক রাখুন", "পানি ও খাবার রাখুন", "বিএমডি/৯৯৯ আপডেট অনুসরণ করুন")
      ),
      DisasterAlert(
        id = "alert_earthquake_dhaka_1",
        type = DisasterType.EARTHQUAKE,
        severity = AlertSeverity.ADVISORY,
        titleEn = "Earthquake safety drill reminder — Dhaka",
        titleBn = "ভূমিকম্প নিরাপত্তা ড্রিল রিমাইন্ডার — ঢাকা",
        area = "Dhaka",
        messageEn = "Offline demo advisory: drop, cover under sturdy furniture, hold on, and move to an open space after shaking stops.",
        messageBn = "অফলাইন ডেমো সতর্কতা: ঝাঁকুনি শুরু হলে নিচু হয়ে মজবুত আসবাবের নিচে আশ্রয় নিন, ধরে থাকুন; ঝাঁকুনি থামলে খোলা জায়গায় যান।",
        issuedAtMillis = nowMillis - 12 * hour,
        expiresAtMillis = nowMillis + 60 * hour,
        source = "Demo advisory based on Bangladesh disaster management public guidance",
        checklistEn = listOf("Drop, cover, hold on", "Stay away from windows", "Use stairs after shaking", "Check for injuries and gas leaks"),
        checklistBn = listOf("নিচু হয়ে মজবুত আসবাবের নিচে আশ্রয় নিন", "জানালা থেকে দূরে থাকুন", "ঝাঁকুনি থামলে সিঁড়ি ব্যবহার করুন", "আহত ও গ্যাস লিক পরীক্ষা করুন")
      ),
      DisasterAlert(
        id = "alert_lightning_rajshahi_1",
        type = DisasterType.STORM,
        severity = AlertSeverity.ADVISORY,
        titleEn = "Thunderstorm & lightning precaution — Rajshahi region",
        titleBn = "বজ্রঝড় ও বজ্রপাত সতর্কতা — রাজশাহী অঞ্চল",
        area = "Rajshahi",
        messageEn = "Offline demo advisory: move indoors when thunder is heard; avoid open fields, tall trees, and metal structures.",
        messageBn = "অফলাইন ডেমো সতর্কতা: বজ্রের শব্দ শুনলে ঘরের ভেতরে যান; খোলা মাঠ, লম্বা গাছ ও ধাতব কাঠামো এড়ান।",
        issuedAtMillis = nowMillis - 1 * hour,
        expiresAtMillis = nowMillis + 11 * hour,
        source = "Demo advisory based on BMD storm warning guidance",
        checklistEn = listOf("Go indoors", "Avoid open fields and tall trees", "Unplug electronics if safe", "Call 999 for lightning injuries"),
        checklistBn = listOf("ঘরের ভেতরে যান", "খোলা মাঠ ও লম্বা গাছ এড়ান", "নিরাপদ হলে বৈদ্যুতিক প্লাগ খুলুন", "বজ্রপাতে আহত হলে ৯৯৯-এ কল করুন")
      )
    )
  }

  fun filterDisasterAlerts(
    alerts: List<DisasterAlert>,
    areaQuery: String = "",
    type: DisasterType? = null,
    severity: AlertSeverity? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): List<DisasterAlert> {
    val q = areaQuery.trim().lowercase(Locale.US)
    return alerts.filter { alert ->
      alert.isActive(nowMillis) &&
        (q.isEmpty() || alert.area.lowercase(Locale.US).contains(q) || alert.titleEn.lowercase(Locale.US).contains(q) ||
          alert.titleBn.contains(areaQuery.trim(), ignoreCase = true)) &&
        (type == null || alert.type == type) &&
        (severity == null || alert.severity == severity)
    }.sortedWith(compareByDescending<DisasterAlert> { it.severity.priority }.thenByDescending { it.issuedAtMillis })
  }

  fun disasterSafetyChecklist(type: DisasterType): List<String> = when (type) {
    DisasterType.FIRE -> listOf(
      "Raise alarm and call 999 / Fire Service.",
      "Evacuate through stairs immediately — never use the lift.",
      "Stay low under smoke and cover nose/mouth with a damp cloth.",
      "Do not re-enter for belongings; stop, drop, and roll if clothes catch fire."
    )
    DisasterType.FLOOD -> listOf(
      "Move to higher ground or a designated shelter early.",
      "Never walk/drive through moving water or open drains.",
      "Switch off electricity/gas at mains if safe.",
      "Carry dry food, water, medicines, and important documents in a waterproof bag."
    )
    DisasterType.CYCLONE -> listOf(
      "Identify and move to the nearest cyclone shelter before landfall.",
      "Secure loose roofing/objects and keep documents protected.",
      "Charge phone/power bank and store drinking water and dry food.",
      "Follow BMD/FFWC and 999 official updates only."
    )
    DisasterType.EARTHQUAKE -> listOf(
      "Drop, cover under sturdy furniture, and hold on during shaking.",
      "Stay away from windows and heavy hanging objects.",
      "After shaking stops, use stairs (not lifts) and move to open space.",
      "Check for injuries, gas leaks, and structural damage; call 999."
    )
    DisasterType.STORM, DisasterType.LANDSLIDE, DisasterType.OTHER -> listOf(
      "Move away from open fields, tall trees, slopes, and metal structures.",
      "Go indoors and unplug devices when safe during storms.",
      "Call 999 for injuries or trapped persons.",
      "Follow verified official advisories before travelling."
    )
  }

  // ---------------------------------------------------------------------------
  // 11. Crash Detection Evaluation (always confirmation-gated)
  // ---------------------------------------------------------------------------

  const val CRASH_CAN_AUTO_TRIGGER_SOS = false
  const val CRASH_REQUIRES_CONFIRMATION = true

  data class CrashAssessment(
    val impactG: Float,
    val rotationRadPerSec: Float,
    val postImpactImmobileMs: Long,
    val isImpactDetected: Boolean,
    val isLikelyCrash: Boolean,
    val confidence: Float,
    val severity: String,
    val reason: String,
    val requiresUserConfirmation: Boolean = true,
    val canAutoTriggerSos: Boolean = false
  )

  fun evaluateCrashImpact(
    accelMagnitudeG: Float,
    gyroMagnitude: Float,
    postImpactImmobileMs: Long = 0L,
    impactThresholdG: Float = 2.7f,
    gyroThreshold: Float = 2.5f,
    immobilityThresholdMs: Long = 8_000L,
    extremeThresholdG: Float = 4.0f
  ): CrashAssessment {
    val g = if (accelMagnitudeG.isFinite()) accelMagnitudeG.coerceAtLeast(0f) else 0f
    val rot = if (gyroMagnitude.isFinite()) gyroMagnitude.coerceAtLeast(0f) else 0f
    val immobile = postImpactImmobileMs.coerceAtLeast(0L)
    val impact = g >= impactThresholdG || (g >= 1.8f && rot >= gyroThreshold)
    val likely = g >= extremeThresholdG || (impact && (rot >= gyroThreshold || immobile >= immobilityThresholdMs))
    val confidence = when {
      g >= extremeThresholdG -> 0.95f
      likely -> 0.8f
      impact -> 0.6f
      else -> 0.1f
    }
    val severity = when {
      g >= 5.0f -> "SEVERE"
      g >= extremeThresholdG -> "HIGH"
      likely -> "MODERATE"
      impact -> "LOW"
      else -> "NONE"
    }
    val reason = when {
      g >= extremeThresholdG -> "Extreme impact ${"%.1f".format(Locale.US, g)}g exceeded ${extremeThresholdG}g threshold."
      likely -> "High impact ${"%.1f".format(Locale.US, g)}g with ${if (rot >= gyroThreshold) "rotation ${"%.1f".format(Locale.US, rot)} rad/s" else "post-impact immobility ${immobile / 1000}s"}."
      impact -> "Impact-like acceleration detected but combined rotation/immobility not met; ask the user before any SOS."
      else -> "No crash-level impact detected."
    }
    return CrashAssessment(
      impactG = g,
      rotationRadPerSec = rot,
      postImpactImmobileMs = immobile,
      isImpactDetected = impact,
      isLikelyCrash = likely,
      confidence = confidence,
      severity = severity,
      reason = reason,
      requiresUserConfirmation = true,
      canAutoTriggerSos = false
    )
  }

  // ---------------------------------------------------------------------------
  // 12. Post-Incident Assistance + Live Location Share Message
  // ---------------------------------------------------------------------------

  fun postIncidentResources(): List<PostIncidentResource> = listOf(
    PostIncidentResource("pi_med_999", PostIncidentCategory.MEDICAL, "National Emergency / Ambulance", "999", "Emergency ambulance, police, and fire dispatch.", "24/7"),
    PostIncidentResource("pi_med_occ", PostIncidentCategory.MEDICAL, "One-Stop Crisis Centre (OCC)", "109", "Hospital-based medical, forensic, and psychosocial support for women and children.", "Hospital hours"),
    PostIncidentResource("pi_med_dghs", PostIncidentCategory.MEDICAL, "Dhaka Medical College Hospital", "+880255165088", "Major government hospital emergency department (Dhaka).", "24/7 emergency"),
    PostIncidentResource("pi_legal_16699", PostIncidentCategory.LEGAL, "National Legal Aid Services (NLASO)", "16699", "Toll-free government legal aid information and panel lawyer referral.", "Government hours"),
    PostIncidentResource("pi_legal_blast", PostIncidentCategory.LEGAL, "BLAST", "01715220220", "Free legal counseling, representation, and emergency legal helpline.", "See provider"),
    PostIncidentResource("pi_legal_ask", PostIncidentCategory.LEGAL, "Ain o Salish Kendra (ASK)", "01724415668", "Legal counseling, mediation, and safe shelter referrals.", "Office hours"),
    PostIncidentResource("pi_psych_kaan", PostIncidentCategory.PSYCHOLOGICAL, "Kaan Pete Roi", "+8809612119911", "Confidential emotional support helpline.", "See provider page"),
    PostIncidentResource("pi_psych_moner", PostIncidentCategory.PSYCHOLOGICAL, "Moner Bondhu", "+8801776632344", "Mental health support, counseling, and psychosocial first aid.", "24/7 support"),
    PostIncidentResource("pi_psych_nimh", PostIncidentCategory.PSYCHOLOGICAL, "National Institute of Mental Health", "+8801340337733", "Government psychiatric hospital and trauma support (Dhaka).", "Hospital hours"),
    PostIncidentResource("pi_shelter_occ", PostIncidentCategory.SHELTER, "OCC Emergency Shelter / Safe Home", "109", "Emergency shelter and protection referral through One-Stop Crisis Centres.", "24/7 helpline"),
    PostIncidentResource("pi_shelter_mahila", PostIncidentCategory.SHELTER, "Bangladesh Mahila Samity Safe Haven", "+88029334543", "Safe haven and support for women in distress (Dhaka).", "Office hours"),
    PostIncidentResource("pi_shelter_1098", PostIncidentCategory.SHELTER, "Child Helpline / Child Shelter Referral", "1098", "Protective shelter and rescue referral for children at risk.", "24/7")
  )

  fun postIncidentRecoveryChecklist(): List<String> = listOf(
    "Get medical care and document visible injuries with a doctor's note or photos if you consent.",
    "Preserve evidence safely (screenshots, voice notes, witness contacts) before it is lost or deleted.",
    "File a General Diary (GD) or FIR if you wish to report; keep the receipt and officer details.",
    "Call a trusted contact or helpline (109 / Kaan Pete Roi / Moner Bondhu) so you are not alone.",
    "Arrange a safe place to stay and transport; avoid returning alone to the incident location.",
    "Seek free legal aid (16699 / BLAST / ASK) to understand your rights and next steps.",
    "Follow up on medical, legal, and counseling appointments; note dates and reference numbers."
  )

  fun buildLiveLocationShareMessage(
    location: GeoLocation?,
    journeySummary: String = "",
    message: String = "",
    nowMillis: Long = System.currentTimeMillis()
  ): String {
    val formatted = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nowMillis))
    return buildString {
      appendLine("RAMISA LIVE LOCATION SHARE")
      appendLine("Time: $formatted")
      if (journeySummary.isNotBlank()) appendLine("Journey: $journeySummary")
      if (location?.isAvailable == true) {
        appendLine("Live coordinates: ${String.format(Locale.US, "%.5f", location.latitude)}, ${String.format(Locale.US, "%.5f", location.longitude)}")
        appendLine("Location: ${location.addressName}")
        appendLine("Map: https://www.google.com/maps?q=${location.latitude},${location.longitude}")
      } else {
        appendLine("Location: unavailable — enable GPS permission and refresh before sharing.")
      }
      if (message.isNotBlank()) appendLine("Status note: ${message.trim()}")
      append("Consent-based live share. Reply to confirm you received this location.")
    }.trimEnd()
  }

  private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }
}
