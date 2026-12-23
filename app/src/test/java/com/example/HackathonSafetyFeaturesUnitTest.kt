package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.RamisaSafetyEngine
import com.example.data.local.UserDao
import com.example.data.local.UserProfileEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.repository.AppSessionManager
import com.example.data.repository.AuthRepositoryImpl
import com.example.data.repository.HazardReportsRepositoryImpl
import com.example.data.repository.ProfileRepositoryImpl
import com.example.data.repository.SafePlacesRepositoryImpl
import com.example.domain.model.AgeCategory
import com.example.domain.model.AlertSeverity
import com.example.domain.model.DisasterAlert
import com.example.domain.model.DisasterType
import com.example.domain.model.EmergencyContact
import com.example.domain.model.EvidenceInput
import com.example.domain.model.EvidenceType
import com.example.domain.model.GeoLocation
import com.example.domain.model.HazardCategory
import com.example.domain.model.HazardReport
import com.example.domain.model.HazardVerificationStatus
import com.example.domain.model.MissingPersonAlert
import com.example.domain.model.PlaceType
import com.example.domain.model.PostIncidentCategory
import com.example.domain.model.TriggerType
import com.example.domain.model.UserProfile
import com.example.domain.model.UserType
import com.example.features.safetytools.BreakdownAssistanceViewModel
import com.example.features.safetytools.CrashDetectionViewModel
import com.example.features.safetytools.DisasterAlertsViewModel
import com.example.features.safetytools.EvidenceAnalyzerViewModel
import com.example.features.safetytools.IncidentClassifierViewModel
import com.example.features.safetytools.MedicalEmergencyModeViewModel
import com.example.features.safetytools.MissingPersonViewModel
import com.example.features.safetytools.MultimodalHazardViewModel
import com.example.features.safetytools.VerifiedAssistantViewModel
import com.example.features.safetytools.VoiceToReportViewModel
import com.example.features.threat.ThreatGuardViewModel
import com.example.features.journey.JourneyViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HackathonSafetyFeaturesUnitTest {
  private val dispatcher = StandardTestDispatcher()

  @Before fun setUp() {
    Dispatchers.setMain(dispatcher)
    AppSessionManager.logout()
  }

  @After fun tearDown() {
    Dispatchers.resetMain()
    AppSessionManager.logout()
  }

  // -------------------------------------------------------------------------
  // Global invariants
  // -------------------------------------------------------------------------

  @Test fun `all AI helpers preserve no autonomous or delayed SOS invariant`() {
    assertFalse(RamisaSafetyEngine.CAN_AUTONOMOUSLY_TRIGGER_SOS)
    assertFalse(RamisaSafetyEngine.CAN_DELAY_SOS)
    assertFalse(RamisaSafetyEngine.CRASH_CAN_AUTO_TRIGGER_SOS)
    assertTrue(RamisaSafetyEngine.CRASH_REQUIRES_CONFIRMATION)

    val crash = RamisaSafetyEngine.evaluateCrashImpact(5.5f, 3.2f, 9_000L)
    assertFalse(crash.canAutoTriggerSos)
    assertTrue(crash.requiresUserConfirmation)

    val distress = RamisaSafetyEngine.detectDistressPhrases("help me")
    assertFalse(distress.canAutoTriggerSos)
    assertTrue(distress.requiresConfirmation)
  }

  // -------------------------------------------------------------------------
  // Feature 16: 5-domain classification + backward compatible summaries
  // -------------------------------------------------------------------------

  @Test fun `incident classifier covers all five response domains`() {
    fun domainFor(note: String, situation: RamisaSafetyEngine.IncidentSituation? = null) =
      RamisaSafetyEngine.classifyIncident(
        RamisaSafetyEngine.IncidentContextInput(selectedSituation = situation, userNote = note)
      )

    val medical = domainFor("I cut my hand badly and blood is not stopping")
    assertEquals(RamisaSafetyEngine.IncidentDomain.MEDICAL, medical.domain)
    assertTrue(medical.matchedSignals.isNotEmpty())
    assertTrue(medical.domainLabelBn.isNotBlank())

    val physical = domainFor("A man is following me and threatened me with a knife")
    assertEquals(RamisaSafetyEngine.IncidentDomain.PHYSICAL, physical.domain)

    val environmental = domainFor("There is fire and smoke coming from the shop")
    assertEquals(RamisaSafetyEngine.IncidentDomain.ENVIRONMENTAL, environmental.domain)

    val road = domainFor("Bus and truck collided on the highway, someone is injured")
    assertEquals(RamisaSafetyEngine.IncidentDomain.ROAD, road.domain)

    val cyber = domainFor("Fake profile is blackmailing me for bKash and OTP")
    assertEquals(RamisaSafetyEngine.IncidentDomain.CYBER, cyber.domain)

    val bangla = domainFor("রাস্তায় আগুন লেগেছে এবং ধোঁয়া উঠছে")
    assertEquals(RamisaSafetyEngine.IncidentDomain.ENVIRONMENTAL, bangla.domain)

    val situation = domainFor("", RamisaSafetyEngine.IncidentSituation.MEDICAL_EMERGENCY)
    assertEquals(RamisaSafetyEngine.IncidentDomain.MEDICAL, situation.domain)
  }

  @Test fun `summary remains backward compatible and enriches domain fields`() {
    val transit = RamisaSafetyEngine.classifyAndSummarizeIncident(
      RamisaSafetyEngine.IncidentContextInput(
        selectedSituation = RamisaSafetyEngine.IncidentSituation.UNSAFE_RIDE,
        userNote = "CNG driver took a lonely route"
      )
    )
    assertEquals(RamisaSafetyEngine.IncidentCategory.TRANSIT_INCIDENT, transit.category)
    assertEquals("Transit / Ride Safety", transit.categoryLabel)
    assertTrue(transit.detailedSummary.contains("does not delay or control SOS"))
    assertEquals(RamisaSafetyEngine.IncidentDomain.ROAD, transit.domain)
    assertEquals("Road", transit.domainLabel)
    assertTrue(transit.domainSignals.isNotEmpty())
    assertTrue(transit.suggestedGuidanceIds.isNotEmpty())

    val checkin = RamisaSafetyEngine.classifyAndSummarizeIncident(
      RamisaSafetyEngine.IncidentContextInput(triggerType = TriggerType.SAFETY_CHECK_TIMEOUT)
    )
    assertEquals(RamisaSafetyEngine.IncidentCategory.CHECKIN_TIMEOUT, checkin.category)
    val location = GeoLocation(23.7461, 90.3742, "Dhanmondi, Dhaka")
    val located = RamisaSafetyEngine.classifyAndSummarizeIncident(
      RamisaSafetyEngine.IncidentContextInput(userNote = "fire on floor", location = location)
    )
    assertTrue(located.detailedSummary.contains("Dhanmondi, Dhaka"))
    assertEquals(RamisaSafetyEngine.IncidentDomain.ENVIRONMENTAL, located.domain)
    assertTrue(located.conciseSmsSummary.contains("Fire / Flood", ignoreCase = true) || located.conciseSmsSummary.contains("Environmental", ignoreCase = true))
  }

  // -------------------------------------------------------------------------
  // Feature 12: Bangla / Banglish / English distress phrase detection
  // -------------------------------------------------------------------------

  @Test fun `distress phrase detection recognises Bangla Banglish and English`() {
    val bangla = RamisaSafetyEngine.detectDistressPhrases("বাঁচাও, আমাকে ছাড়ো!")
    assertTrue(bangla.isDistressDetected)
    assertTrue(bangla.matchedPhrases.size >= 2)
    assertEquals(0.95f, bangla.confidence, 0.001f)
    assertTrue(bangla.matchedPhrases.any { it.language.contains("Bangla") })
    assertFalse(bangla.canAutoTriggerSos)
    assertTrue(bangla.requiresConfirmation)

    val banglish = RamisaSafetyEngine.detectDistressPhrases("bachao amake, please")
    assertTrue(banglish.isDistressDetected)
    assertTrue(banglish.matchedPhrases.any { it.text == "bachao" })

    val english = RamisaSafetyEngine.detectDistressPhrases("please help me now")
    assertTrue(english.isDistressDetected)
    assertTrue(english.matchedPhrases.any { it.text == "help me" })

    val custom = RamisaSafetyEngine.detectDistressPhrases("ami eka, kew nei", extraPhrases = listOf("ami eka"))
    assertTrue(custom.isDistressDetected)

    val none = RamisaSafetyEngine.detectDistressPhrases("I am at home safe with family")
    assertFalse(none.isDistressDetected)
    assertTrue(none.matchedPhrases.isEmpty())
    assertEquals(0f, none.confidence, 0f)
  }

  // -------------------------------------------------------------------------
  // Feature 13: Voice-to-report
  // -------------------------------------------------------------------------

  @Test fun `voice report builder creates structured bilingual draft with details`() {
    val location = GeoLocation(23.7389, 90.3956, "Shahbagh, Dhaka")
    val report = RamisaSafetyEngine.buildVoiceIncidentReport(
      transcript = "I am near Shahbagh bus stop. A CNG driver threatened me with a rod. " +
        "There are 2 men and plate number 123456. I am scared and need help.",
      location = location,
      timestampMillis = 1_700_000_000_000L
    )
    assertEquals(1_700_000_000_000L, report.timestampMillis)
    assertTrue(report.categoryEn.isNotBlank() && report.categoryBn.isNotBlank())
    assertTrue(report.domainName.isNotBlank())
    assertTrue(report.locationText.contains("Shahbagh"))
    assertTrue(report.involvedDetails.any { it.contains("123456") })
    assertTrue(report.involvedDetails.any { it.contains("Vehicle/driver") })
    assertTrue(report.involvedDetails.any { it.contains("Possible weapon") })
    assertTrue(report.involvedDetails.any { it.contains("Group size mentioned: 2") })
    assertTrue(report.recommendedActions.isNotEmpty())
    assertTrue(report.reportText.contains("Draft report only"))
    assertTrue(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(report.formattedTime))

    val bangla = RamisaSafetyEngine.buildVoiceIncidentReport(
      transcript = "আমি ধানমন্ডি ২৭ নম্বর রোডে আছি। আমার সাথে খারাপ ব্যবহার করা হচ্ছে এবং সাহায্য দরকার।",
      timestampMillis = 1_700_000_100_000L
    )
    assertTrue(bangla.reportText.contains("ধানমন্ডি"))
    assertTrue(bangla.recommendedActions.isNotEmpty())
    assertTrue(bangla.categoryBn.isNotBlank())
  }

  // -------------------------------------------------------------------------
  // Feature 14: Multimodal hazard fallback
  // -------------------------------------------------------------------------

  @Test fun `multimodal hazard fallback is deterministic and requires human review`() {
    val fire = RamisaSafetyEngine.analyzeHazardImageFallback(
      visualTags = listOf("fire", "smoke"),
      hintText = "Smoke from shop near Road 27",
      fileName = "photo1.jpg"
    )
    assertEquals(HazardCategory.FIRE_HAZARD, fire.detectedCategory)
    assertEquals(0.9f, fire.confidence, 0.001f)
    assertEquals(6, fire.suggestedTtlHours)
    assertTrue(fire.requiresHumanReview)
    assertTrue(fire.indicators.isNotEmpty())
    assertTrue(fire.methodology.contains("offline", ignoreCase = true))

    val road = RamisaSafetyEngine.analyzeHazardImageFallback(visualTags = listOf("pothole"))
    assertEquals(HazardCategory.DANGEROUS_ROAD, road.detectedCategory)
    assertEquals(48, road.suggestedTtlHours)
    assertTrue(road.requiresHumanReview)

    val flood = RamisaSafetyEngine.analyzeHazardImageFallback(visualTags = listOf("water", "flood"))
    assertEquals(HazardCategory.FLOOD_DISASTER, flood.detectedCategory)
    assertEquals(6, flood.suggestedTtlHours)

    val warm = RamisaSafetyEngine.analyzeHazardImageFallback(averageColorHex = "#E85A20")
    assertEquals(HazardCategory.FIRE_HAZARD, warm.detectedCategory)
    assertTrue(warm.confidence < 0.6f)
    assertTrue(warm.requiresHumanReview)

    val dark = RamisaSafetyEngine.analyzeHazardImageFallback(brightness = 0.05f)
    assertEquals(HazardCategory.POOR_LIGHTING, dark.detectedCategory)
    assertTrue(dark.confidence < 0.6f)

    val unknown = RamisaSafetyEngine.analyzeHazardImageFallback()
    assertEquals(HazardCategory.OTHER, unknown.detectedCategory)
    assertTrue(unknown.indicators.any { it.contains("manual description") })
    assertTrue(unknown.requiresHumanReview)
  }

  // -------------------------------------------------------------------------
  // Feature 15: Verified RAG assistant
  // -------------------------------------------------------------------------

  @Test fun `verified assistant cites reviewed knowledge and never fabricates`() {
    assertTrue(RamisaSafetyEngine.VERIFIED_EMERGENCY_KNOWLEDGE.isNotEmpty())
    RamisaSafetyEngine.VERIFIED_EMERGENCY_KNOWLEDGE.forEach { entry ->
      assertTrue(entry.id.isNotBlank())
      assertTrue(entry.titleEn.isNotBlank() && entry.titleBn.isNotBlank())
      assertTrue(entry.sourceUrl.startsWith("http"))
      assertTrue(entry.stepsEn.isNotEmpty() && entry.stepsBn.isNotEmpty())
    }

    val bleeding = RamisaSafetyEngine.answerVerifiedEmergencyQuery(
      "How do I stop severe bleeding before help arrives?"
    )
    assertTrue(bleeding.grounded)
    assertTrue(bleeding.matchedEntries.isNotEmpty())
    assertTrue(bleeding.citations.isNotEmpty())
    assertTrue(bleeding.answerText.contains("Source:"))
    assertTrue(bleeding.answerText.contains("বাংলা:"))
    assertTrue(bleeding.answerText.contains("999"))
    assertTrue(bleeding.disclaimer.contains("reviewed", ignoreCase = true))

    val fire = RamisaSafetyEngine.answerVerifiedEmergencyQuery("fire in my building")
    assertTrue(fire.matchedEntries.any { it.id == "vk_fire" })

    val unknown = RamisaSafetyEngine.answerVerifiedEmergencyQuery("quantum unicorn recipe")
    assertFalse(unknown.grounded)
    assertTrue(unknown.matchedEntries.isEmpty())
    assertTrue(unknown.answerText.contains("No verified knowledge-base entry"))
    assertTrue(unknown.answerText.contains("999"))
    assertTrue(unknown.citations.isNotEmpty())
  }

  // -------------------------------------------------------------------------
  // Feature 17: Duplicate hazard detection
  // -------------------------------------------------------------------------

  @Test fun `duplicate hazard detection uses text similarity and proximity`() {
    val now = 1_000_000L
    val existing = HazardReport(
      id = "h1",
      title = "Deep open manhole beside Dhanmondi 27 footpath",
      areaName = "Dhanmondi",
      category = HazardCategory.DANGEROUS_ROAD,
      verificationStatus = HazardVerificationStatus.UNVERIFIED_REPORT,
      latitude = 23.7508,
      longitude = 90.3735,
      observation = "Open manhole without cover at night near bus stop",
      reportedAtMillis = now - 10_000L,
      expiresAtMillis = now + 3_600_000L
    )

    val match = RamisaSafetyEngine.findDuplicateHazardReport(
      title = "Open manhole on Dhanmondi 27 footpath",
      observation = "Manhole cover missing beside bus stop at night",
      category = HazardCategory.DANGEROUS_ROAD,
      latitude = 23.7509,
      longitude = 90.3736,
      existing = listOf(existing),
      nowMillis = now
    )
    assertNotNull(match)
    assertTrue(match!!.textSimilarity >= 0.45f)
    assertTrue(match.distanceKm < 0.1)
    assertTrue(match.categoryMatches)
    assertTrue(match.combinedScore > 0.5f)

    val farAway = RamisaSafetyEngine.findDuplicateHazardReport(
      title = existing.title,
      observation = existing.observation,
      category = existing.category,
      latitude = 23.8103,
      longitude = 90.4125,
      existing = listOf(existing),
      nowMillis = now
    )
    assertNull(farAway)

    val expired = existing.copy(expiresAtMillis = now - 1L)
    val expiredMatch = RamisaSafetyEngine.findDuplicateHazardReport(
      title = existing.title,
      observation = existing.observation,
      category = existing.category,
      latitude = existing.latitude,
      longitude = existing.longitude,
      existing = listOf(expired),
      nowMillis = now
    )
    assertNull(expiredMatch)

    val unrelated = RamisaSafetyEngine.findDuplicateHazardReport(
      title = "Broken streetlight",
      observation = "Lamp post dark",
      category = HazardCategory.POOR_LIGHTING,
      latitude = existing.latitude,
      longitude = existing.longitude,
      existing = listOf(existing),
      nowMillis = now
    )
    assertNull(unrelated)
  }

  @Test fun `hazard repository finds duplicate before creating another report`() = runTest(dispatcher) {
    val context = ApplicationProvider.getApplicationContext<Application>()
    File(context.noBackupFilesDir, "hazard-reports.json").delete()
    var now = 5_000_000L
    val repo = HazardReportsRepositoryImpl(context, clock = { now })

    assertTrue(
      repo.submitHazardReport(
        title = "Open manhole near Dhanmondi 27 bus stop",
        areaName = "Dhanmondi",
        observation = "Uncovered drain beside the footpath at night",
        category = HazardCategory.DANGEROUS_ROAD,
        ttlHours = 6,
        lat = 23.7508,
        lng = 90.3735,
        nowMillis = now
      )
    )
    val duplicate = repo.findDuplicateHazardReport(
      title = "Uncovered manhole at Dhanmondi 27 bus stop",
      areaName = "Dhanmondi",
      observation = "Open drain on footpath at night",
      category = HazardCategory.DANGEROUS_ROAD,
      lat = 23.7509,
      lng = 90.3736,
      nowMillis = now + 1_000L
    )
    assertNotNull(duplicate)
    assertEquals(1, repo.getActiveHazardReports(now + 1_000L).size)

    now += 6 * 3_600_000L + 1_000L
    assertNull(
      repo.findDuplicateHazardReport(
        title = "Open manhole near Dhanmondi 27 bus stop",
        areaName = "Dhanmondi",
        observation = "Uncovered drain beside the footpath at night",
        category = HazardCategory.DANGEROUS_ROAD,
        lat = 23.7508,
        lng = 90.3735,
        nowMillis = now
      )
    )
  }

  // -------------------------------------------------------------------------
  // Feature 18: Evidence analysis
  // -------------------------------------------------------------------------

  @Test fun `evidence bundle sorts chronologically categorizes and tags items`() {
    val now = 1_700_000_500_000L
    val items = listOf(
      EvidenceInput(
        id = "ev_late",
        type = EvidenceType.TEXT_NOTE,
        label = "Witness note",
        extractedText = "CNG plate 123456, driver near Shahbagh",
        capturedAtMillis = now - 1_000L
      ),
      EvidenceInput(
        id = "ev_early",
        type = EvidenceType.AUDIO,
        label = "Threat voicemail transcript",
        extractedText = "Send bKash OTP or we leak the photo, threatened caller",
        capturedAtMillis = now - 60_000L
      ),
      EvidenceInput(
        id = "ev_mid",
        type = EvidenceType.IMAGE,
        label = "Injury photo note",
        extractedText = "Bleeding hand injury after assault, hospital visit needed",
        capturedAtMillis = now - 30_000L
      )
    )
    val bundle = RamisaSafetyEngine.structureEvidenceBundle(items, nowMillis = now)
    assertEquals(3, bundle.items.size)
    assertEquals(listOf("ev_early", "ev_mid", "ev_late"), bundle.items.map { it.id })
    assertEquals("Cyber / Fraud", bundle.items[0].category)
    assertTrue(bundle.items[0].tags.any { it.contains("Financial/Cyber") })
    assertTrue(bundle.items[0].tags.any { it.contains("Threat", ignoreCase = true) || it.contains("Cyber") })
    assertEquals("Medical", bundle.items[1].category)
    assertEquals("Road / Transit", bundle.items[2].category)
    assertTrue(bundle.items[2].tags.any { it.contains("Vehicle") })
    assertTrue(bundle.shareableText.contains("RAMISA STRUCTURED EVIDENCE BUNDLE"))
    assertTrue(bundle.shareableText.contains("Review and redact"))
    assertTrue(bundle.suggestedFileName.endsWith(".txt"))
    assertTrue(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(bundle.items[0].formattedTime))
  }

  // -------------------------------------------------------------------------
  // Feature 2: Medical card
  // -------------------------------------------------------------------------

  @Test fun `medical emergency card includes medical fields and enabled contacts`() {
    val profile = UserProfile(
      name = "Ayesha Rahman",
      phone = "+8801711111111",
      bloodGroup = "B+",
      emergencyNote = "Asthma inhaler in bag",
      allergies = "Penicillin, peanuts",
      medications = "Salbutamol inhaler",
      medicalConditions = "Asthma, type 2 diabetes",
      guardianName = "Karim Rahman",
      guardianPhone = "+8801811111111"
    )
    val contacts = listOf(
      EmergencyContact("c1", "Karim", "+8801811111111", "Father", 1, smsEnabled = true, callEnabled = true),
      EmergencyContact("c2", "Disabled", "+8801911111111", "Friend", 2, smsEnabled = false, callEnabled = false)
    )
    val card = RamisaSafetyEngine.buildMedicalEmergencyCard(profile, contacts)
    assertEquals("B+", card.bloodGroup)
    assertEquals("Penicillin, peanuts", card.allergies)
    assertEquals("Salbutamol inhaler", card.medications)
    assertEquals("Asthma, type 2 diabetes", card.medicalConditions)
    assertEquals(listOf("c1"), card.emergencyContacts.map { it.id })
    assertTrue(card.shareText.contains("Allergies: Penicillin, peanuts"))
    assertTrue(card.shareText.contains("Medications: Salbutamol inhaler"))
    assertTrue(card.shareText.contains("Medical Conditions: Asthma, type 2 diabetes"))
    assertTrue(card.shareText.contains("Karim (Father)"))
    assertTrue(card.shareText.contains("call 999"))

    val empty = RamisaSafetyEngine.buildMedicalEmergencyCard(UserProfile(name = "", phone = "", bloodGroup = ""))
    assertTrue(empty.shareText.contains("Allergies: None recorded"))
    assertTrue(empty.shareText.contains("Guardian: Not set"))
    assertTrue(empty.emergencyContacts.isEmpty())
  }

  // -------------------------------------------------------------------------
  // Feature 8: Missing person
  // -------------------------------------------------------------------------

  @Test fun `missing person generates shareable alert and GD draft`() {
    val alert = MissingPersonAlert(
      id = "mp1",
      fullName = "Rafiq Hasan",
      age = "72",
      physicalDescription = "Grey hair, wooden cane",
      clothingDescription = "White panjabi and sandals",
      lastSeenLocation = "Dhanmondi 27 bus stop, Dhaka",
      lastSeenTime = "Today 5:30 PM",
      medicalNotes = "Diabetes, may be disoriented",
      guardianName = "Ayesha Hasan",
      guardianPhone = "+8801712345678",
      additionalInfo = "May have taken a rickshaw toward Mohammadpur"
    )
    val docs = RamisaSafetyEngine.buildMissingPersonDocuments(alert)
    assertTrue(docs.shareMessage.contains("MISSING PERSON ALERT"))
    assertTrue(docs.shareMessage.contains("Rafiq Hasan"))
    assertTrue(docs.shareMessage.contains("Dhanmondi 27 bus stop"))
    assertTrue(docs.shareMessage.contains("Ayesha Hasan"))
    assertTrue(docs.shareMessage.contains("999"))
    assertTrue(docs.shareMessage.contains("1098"))
    assertTrue(docs.shareMessage.contains("Share verified information only"))
    assertTrue(docs.gdDraft.contains("GENERAL DIARY (GD)"))
    assertTrue(docs.gdDraft.contains("missing person", ignoreCase = true))
    assertTrue(docs.gdDraft.contains("Grey hair"))
    assertTrue(docs.gdDraft.contains("white panjabi", ignoreCase = true))
    assertTrue(docs.gdDraft.contains("+8801712345678"))
    assertTrue(docs.helplines.any { it.contains("999") })
    assertTrue(docs.helplines.any { it.contains("1098") })
  }

  // -------------------------------------------------------------------------
  // Feature 7: Breakdown assistance
  // -------------------------------------------------------------------------

  @Test fun `breakdown assistance bundles checklist hotlines and location text`() {
    val location = GeoLocation(23.7461, 90.3742, "Dhanmondi 27, Dhaka")
    val bundle = RamisaSafetyEngine.buildBreakdownAssistance(
      vehicleDescription = "White sedan, plate 123456",
      problemType = "Flat tyre / puncture",
      location = location,
      note = "Stopped on the left side near bus stop",
      nowMillis = 1_700_000_000_000L
    )
    assertTrue(bundle.safetyChecklist.size >= 5)
    assertTrue(bundle.hotlines.map { it.number }.containsAll(listOf("999", "16036", "16107")))
    assertTrue(bundle.hotlines.all { it.labelEn.isNotBlank() && it.labelBn.isNotBlank() })
    assertTrue(bundle.locationAvailable)
    assertTrue(bundle.shareMessage.contains("White sedan, plate 123456"))
    assertTrue(bundle.shareMessage.contains("Flat tyre / puncture"))
    assertTrue(bundle.shareMessage.contains("Dhanmondi 27, Dhaka"))
    assertTrue(bundle.shareMessage.contains("https://www.google.com/maps?q=23.7461,90.3742"))
    assertTrue(bundle.shareMessage.contains("16036"))

    val noLocation = RamisaSafetyEngine.buildBreakdownAssistance(
      vehicleDescription = "Motorbike",
      problemType = "Battery failure"
    )
    assertFalse(noLocation.locationAvailable)
    assertTrue(noLocation.shareMessage.contains("Location unavailable"))
  }

  // -------------------------------------------------------------------------
  // Feature 4: Disaster alerts
  // -------------------------------------------------------------------------

  @Test fun `disaster alert sample filtering expiration and checklists work`() {
    val now = 1_700_000_000_000L
    val samples = RamisaSafetyEngine.sampleDisasterAlerts(now)
    assertEquals(5, samples.size)
    assertTrue(samples.all { it.isActive(now) })
    assertTrue(samples.all { it.titleBn.isNotBlank() && it.messageBn.isNotBlank() })
    assertTrue(samples.all { it.checklistEn.isNotEmpty() && it.checklistBn.isNotEmpty() })
    assertTrue(samples.all { it.source.isNotBlank() })

    val dhanmondi = RamisaSafetyEngine.filterDisasterAlerts(samples, areaQuery = "Dhaka", nowMillis = now)
    assertTrue(dhanmondi.isNotEmpty())
    assertTrue(dhanmondi.all { it.area.contains("Dhaka") || it.titleEn.contains("Dhaka") })
    // Sorted by severity priority descending.
    assertEquals(dhanmondi.map { it.severity.priority }.sortedDescending(), dhanmondi.map { it.severity.priority })

    val fire = RamisaSafetyEngine.filterDisasterAlerts(samples, type = DisasterType.FIRE, nowMillis = now)
    assertEquals(1, fire.size)
    assertEquals(DisasterType.FIRE, fire.single().type)

    val critical = RamisaSafetyEngine.filterDisasterAlerts(samples, severity = AlertSeverity.CRITICAL, nowMillis = now)
    assertTrue(critical.isNotEmpty())
    assertTrue(critical.all { it.severity == AlertSeverity.CRITICAL })

    val banglaArea = RamisaSafetyEngine.filterDisasterAlerts(samples, areaQuery = "সিলেট", nowMillis = now)
    assertEquals(1, banglaArea.size)
    assertEquals("Sylhet", banglaArea.single().area)

    val expired = samples + samples.first().copy(id = "expired", expiresAtMillis = now - 1L)
    val active = RamisaSafetyEngine.filterDisasterAlerts(expired, nowMillis = now)
    assertFalse(active.any { it.id == "expired" })

    for (type in DisasterType.entries) {
      val checklist = RamisaSafetyEngine.disasterSafetyChecklist(type)
      assertTrue(checklist.isNotEmpty())
    }
  }

  // -------------------------------------------------------------------------
  // Feature 3: Crash detection evaluation
  // -------------------------------------------------------------------------

  @Test fun `crash evaluation follows thresholds and always requires consent`() {
    val calm = RamisaSafetyEngine.evaluateCrashImpact(1.0f, 0.3f)
    assertFalse(calm.isImpactDetected)
    assertFalse(calm.isLikelyCrash)
    assertTrue(calm.requiresUserConfirmation)
    assertFalse(calm.canAutoTriggerSos)
    assertEquals("NONE", calm.severity)

    val possibleImpact = RamisaSafetyEngine.evaluateCrashImpact(2.9f, 0.4f, 0L)
    assertTrue(possibleImpact.isImpactDetected)
    assertFalse(possibleImpact.isLikelyCrash)
    assertFalse(possibleImpact.canAutoTriggerSos)
    assertTrue(possibleImpact.confidence < 0.8f)

    val likely = RamisaSafetyEngine.evaluateCrashImpact(3.1f, 3.0f, 0L)
    assertTrue(likely.isImpactDetected)
    assertTrue(likely.isLikelyCrash)
    assertTrue(likely.requiresUserConfirmation)
    assertFalse(likely.canAutoTriggerSos)
    assertTrue(likely.reason.contains("rotation"))

    val extreme = RamisaSafetyEngine.evaluateCrashImpact(5.5f, 1.0f, 0L)
    assertTrue(extreme.isLikelyCrash)
    assertEquals("SEVERE", extreme.severity)
    assertEquals(0.95f, extreme.confidence, 0.001f)
    assertFalse(extreme.canAutoTriggerSos)

    val nonFinite = RamisaSafetyEngine.evaluateCrashImpact(Float.NaN, Float.POSITIVE_INFINITY)
    assertFalse(nonFinite.isImpactDetected)
    assertEquals("NONE", nonFinite.severity)

    val immobile = RamisaSafetyEngine.evaluateCrashImpact(2.8f, 0.5f, 10_000L)
    assertTrue(immobile.isImpactDetected && immobile.isLikelyCrash)
    assertTrue(immobile.reason.contains("immobility"))
  }

  // -------------------------------------------------------------------------
  // Feature 19/20: Post-incident + live location
  // -------------------------------------------------------------------------

  @Test fun `post incident support covers all categories and checklist`() {
    val resources = RamisaSafetyEngine.postIncidentResources()
    assertTrue(resources.size >= 8)
    assertEquals(resources.size, resources.map { it.id }.distinct().size)
    assertEquals(PostIncidentCategory.entries.toSet(), resources.map { it.category }.toSet())
    resources.forEach { resource ->
      assertTrue(resource.name.isNotBlank())
      assertTrue(resource.contact.isNotBlank())
      assertTrue(resource.description.isNotBlank())
      assertTrue(resource.category.labelBn.isNotBlank())
    }
    assertTrue(resources.any { it.contact == "999" })
    assertTrue(resources.any { it.contact == "16699" })
    assertTrue(resources.any { it.contact == "1098" })

    val checklist = RamisaSafetyEngine.postIncidentRecoveryChecklist()
    assertTrue(checklist.size >= 5)
    assertTrue(checklist.any { it.contains("evidence", ignoreCase = true) })
    assertTrue(checklist.any { it.contains("legal", ignoreCase = true) })
    assertTrue(checklist.any { it.contains("helpline", ignoreCase = true) })
  }

  @Test fun `live location message includes coordinates consent and unavailable fallback`() {
    val msg = RamisaSafetyEngine.buildLiveLocationShareMessage(
      location = GeoLocation(23.7461, 90.3742, "Dhanmondi, Dhaka"),
      journeySummary = "Dhanmondi 27 -> TSC (Rickshaw)",
      message = "Manual consent-based share",
      nowMillis = 1_700_000_000_000L
    )
    assertTrue(msg.startsWith("RAMISA LIVE LOCATION SHARE"))
    assertTrue(msg.contains("23.74610, 90.37420"))
    assertTrue(msg.contains("Dhanmondi, Dhaka"))
    assertTrue(msg.contains("https://www.google.com/maps?q=23.7461,90.3742"))
    assertTrue(msg.contains("Dhanmondi 27 -> TSC (Rickshaw)"))
    assertTrue(msg.contains("Consent-based live share"))
    assertTrue(msg.contains("Manual consent-based share"))

    val unavailable = RamisaSafetyEngine.buildLiveLocationShareMessage(
      location = null,
      message = "Preview"
    )
    assertTrue(unavailable.contains("Location: unavailable"))
    assertTrue(unavailable.contains("Preview"))
  }

  // -------------------------------------------------------------------------
  // Profile medical fields + nearby services + tests for new view models
  // -------------------------------------------------------------------------

  @Test fun `profile medical fields round trip through entity and repository`() = runTest(dispatcher) {
    val original = UserProfile(
      id = "guest_1",
      name = "Test User",
      phone = "+8801700000000",
      bloodGroup = "O+",
      allergies = "Dust, shrimp",
      medications = "Metformin",
      medicalConditions = "Diabetes"
    )
    val entity = original.toEntity()
    assertEquals("Dust, shrimp", entity.allergies)
    assertEquals("Metformin", entity.medications)
    assertEquals("Diabetes", entity.medicalConditions)
    val roundTrip = entity.toDomain()
    assertEquals(original.allergies, roundTrip.allergies)
    assertEquals(original.medications, roundTrip.medications)
    assertEquals(original.medicalConditions, roundTrip.medicalConditions)

    val dao = TestUserDao()
    dao.saveProfile(original.toEntity())
    assertTrue(AuthRepositoryImpl(dao).loginAsGuest() is com.example.domain.repository.AuthResult.Success)
    val repository = ProfileRepositoryImpl(dao)
    val updated = repository.updateProfile(
      name = "Test User",
      phone = "+8801700000000",
      ageCategory = AgeCategory.ADULT_18_PLUS,
      userType = UserType.ADULT,
      bloodGroup = "O+",
      emergencyNote = "Call guardian",
      guardianName = "Guardian",
      guardianPhone = "+8801711111111",
      allergies = "Peanuts",
      medications = "Inhaler",
      medicalConditions = "Asthma"
    ).getOrThrow()
    assertEquals("Peanuts", updated.allergies)
    assertEquals("Inhaler", updated.medications)
    assertEquals("Asthma", updated.medicalConditions)
    assertEquals("Peanuts", dao.getProfileSync()?.allergies)
    assertEquals("Inhaler", dao.getProfileSync()?.medications)
    assertEquals("Asthma", dao.getProfileSync()?.medicalConditions)
  }

  @Test fun `nearby emergency services include fire shelter and pharmacy filters`() = runTest(dispatcher) {
    val repo = SafePlacesRepositoryImpl()
    val fire = repo.searchPlaces("", PlaceType.FIRE_SERVICE)
    assertTrue(fire.isNotEmpty())
    assertTrue(fire.all { it.type == PlaceType.FIRE_SERVICE && it.phoneNumber == "999" })
    val shelter = repo.searchPlaces("", PlaceType.SHELTER)
    assertTrue(shelter.isNotEmpty())
    assertTrue(shelter.all { it.type == PlaceType.SHELTER })
    val pharmacy = repo.searchPlaces("", PlaceType.PHARMACY)
    assertTrue(pharmacy.isNotEmpty())
    assertTrue(pharmacy.all { it.type == PlaceType.PHARMACY })
    val search = repo.searchPlaces("fire")
    assertTrue(search.any { it.type == PlaceType.FIRE_SERVICE })
    val nearby = repo.getNearbyPlaces(23.7508, 90.3735)
    assertTrue(nearby.isNotEmpty())
    assertEquals(nearby.map { it.distanceKm }.sorted(), nearby.map { it.distanceKm })
    assertTrue(nearby.first().distanceKm < 1.0)
    assertTrue(nearby.all { it.type in PlaceType.entries })
  }

  @Test fun `medical emergency view model reflects profile medical fields`() = runTest(dispatcher) {
    val vm = MedicalEmergencyModeViewModel(RuntimeEnvironment.getApplication())
    vm.applyProfile(
      UserProfile(
        name = "Rahima",
        bloodGroup = "A-",
        allergies = "Sulfa drugs",
        medications = "Insulin",
        medicalConditions = "Diabetes"
      )
    )
    val state = vm.uiState.value
    assertEquals("A-", state.card.bloodGroup)
    assertEquals("Sulfa drugs", state.card.allergies)
    assertEquals("Insulin", state.card.medications)
    assertEquals("Diabetes", state.card.medicalConditions)
    assertTrue(state.card.shareText.contains("Insulin"))
  }

  @Test fun `crash detection view model only opens sos after explicit confirmation`() = runTest(dispatcher) {
    val vm = CrashDetectionViewModel(RuntimeEnvironment.getApplication())

    vm.simulateCrash()
    assertTrue(vm.uiState.value.showConfirmation)
    assertFalse(vm.uiState.value.sosRequested)
    assertTrue(vm.uiState.value.latestAssessment?.isLikelyCrash == true)
    assertFalse(vm.uiState.value.latestAssessment!!.canAutoTriggerSos)
    assertFalse(vm.consumeSosRequest())

    vm.dismissConfirmation()
    assertFalse(vm.uiState.value.showConfirmation)
    assertFalse(vm.uiState.value.sosRequested)
    assertFalse(vm.consumeSosRequest())

    vm.simulateCrash()
    vm.confirmOpenSos()
    assertTrue(vm.uiState.value.sosRequested)
    assertFalse(vm.uiState.value.showConfirmation)
    assertTrue(vm.consumeSosRequest())
    assertFalse(vm.consumeSosRequest())

    // Countdown expiry dismisses the prompt and never sends SOS.
    vm.simulateCrash()
    advanceUntilIdle()
    assertFalse(vm.uiState.value.showConfirmation)
    assertEquals(0, vm.uiState.value.confirmationSecondsRemaining)
    assertFalse(vm.uiState.value.sosRequested)
    assertFalse(vm.consumeSosRequest())
    vm.stopMonitoring()
  }

  @Test fun `disaster alerts view model filters by query type severity and clears selection`() {
    val now = 1_700_000_000_000L
    val vm = DisasterAlertsViewModel(clock = { now })
    assertEquals(5, vm.uiState.value.alerts.size)
    assertEquals(5, vm.uiState.value.filteredAlerts.size)

    vm.updateQuery("Sylhet")
    assertEquals(1, vm.uiState.value.filteredAlerts.size)
    assertEquals("Sylhet", vm.uiState.value.filteredAlerts.single().area)

    vm.updateQuery("")
    vm.toggleType(DisasterType.FIRE)
    assertEquals(DisasterType.FIRE, vm.uiState.value.selectedType)
    assertEquals(1, vm.uiState.value.filteredAlerts.size)
    vm.toggleType(DisasterType.FIRE)
    assertNull(vm.uiState.value.selectedType)
    assertEquals(5, vm.uiState.value.filteredAlerts.size)

    vm.toggleSeverity(AlertSeverity.CRITICAL)
    assertTrue(vm.uiState.value.filteredAlerts.all { it.severity == AlertSeverity.CRITICAL })
    vm.toggleSeverity(AlertSeverity.CRITICAL)
    assertNull(vm.uiState.value.selectedSeverity)

    val alert = vm.uiState.value.filteredAlerts.first()
    vm.selectAlert(alert)
    assertEquals(alert.id, vm.uiState.value.selectedAlert?.id)
    vm.clearSelectedAlert()
    assertNull(vm.uiState.value.selectedAlert)
  }

  @Test fun `breakdown view model builds assistance request without automatic sending`() = runTest(dispatcher) {
    val vm = BreakdownAssistanceViewModel(RuntimeEnvironment.getApplication())
    vm.updateVehicleDescription("Blue CNG 123456")
    vm.updateProblemType("Flat tyre / puncture")
    vm.updateNote("Near Dhanmondi 27 bus stop")
    vm.generateAssistance()
    val bundle = vm.uiState.value.bundle
    assertNotNull(bundle)
    assertTrue(bundle!!.safetyChecklist.isNotEmpty())
    assertTrue(bundle.shareMessage.contains("Blue CNG 123456"))
    assertTrue(bundle.shareMessage.contains("Flat tyre / puncture"))
    assertTrue(bundle.shareMessage.contains("Dhanmondi 27 bus stop"))
    assertFalse(bundle.locationAvailable)
    assertTrue(vm.uiState.value.locationMessage == null)
  }

  @Test fun `missing person view model validates and accumulates saved alerts`() {
    val vm = MissingPersonViewModel(clock = { 1_700_000_000_000L })
    assertNull(vm.generateAlert())
    assertNotNull(vm.uiState.value.errorMessage)

    vm.loadSample()
    val generated = vm.generateAlert()
    assertNotNull(generated)
    assertNull(vm.uiState.value.errorMessage)
    assertNotNull(vm.uiState.value.generatedDocuments)
    assertEquals(1, vm.uiState.value.savedAlerts.size)
    assertTrue(vm.uiState.value.savedAlerts.single().fullName.contains("Rafiq"))

    vm.clearDraft()
    assertEquals(1, vm.uiState.value.savedAlerts.size)
    assertEquals("", vm.uiState.value.fullName)
    assertNull(vm.uiState.value.generatedDocuments)
  }

  @Test fun `voice to report view model handles blank and Bangla samples`() = runTest(dispatcher) {
    val vm = VoiceToReportViewModel(RuntimeEnvironment.getApplication())
    vm.generateReport()
    assertNull(vm.uiState.value.report)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.loadBanglaSample()
    vm.generateReport()
    val report = vm.uiState.value.report
    assertNotNull(report)
    assertTrue(report!!.reportText.contains("আমি ধানমন্ডি"))
    assertTrue(report.categoryEn.isNotBlank())

    vm.loadEnglishSample()
    vm.generateReport()
    assertNotNull(vm.uiState.value.report)
    assertTrue(vm.uiState.value.report!!.reportText.contains("Shahbagh"))
  }

  @Test fun `multimodal hazard view model toggles tags analyzes and resets`() {
    val vm = MultimodalHazardViewModel()
    vm.toggleVisualTag("pothole")
    vm.toggleVisualTag("dark")
    assertEquals(setOf("pothole", "dark"), vm.uiState.value.visualTags)
    vm.toggleVisualTag("dark")
    assertEquals(setOf("pothole"), vm.uiState.value.visualTags)
    vm.updateCustomTag("open manhole")
    vm.addCustomTag()
    assertTrue(vm.uiState.value.visualTags.contains("open manhole"))
    vm.updateHintText("Road 27 footpath")
    vm.analyze()
    val result = vm.uiState.value.result
    assertNotNull(result)
    assertEquals(HazardCategory.DANGEROUS_ROAD, result!!.detectedCategory)
    assertTrue(result.requiresHumanReview)
    vm.reset()
    assertNull(vm.uiState.value.result)
    assertTrue(vm.uiState.value.visualTags.isEmpty())
  }

  @Test fun `verified assistant view model answers suggestions and tracks history`() {
    val vm = VerifiedAssistantViewModel()
    vm.updateQuery("   ")
    vm.ask()
    assertNull(vm.uiState.value.answer)

    vm.askSuggested(0)
    val first = vm.uiState.value.answer
    assertNotNull(first)
    assertTrue(first!!.grounded)
    assertTrue(first.citations.isNotEmpty())
    assertEquals(1, vm.uiState.value.history.size)
    assertTrue(vm.uiState.value.query.contains("fire", ignoreCase = true))

    vm.askSuggested(2)
    assertEquals(2, vm.uiState.value.history.size)
    assertTrue(vm.uiState.value.answer!!.matchedEntries.isNotEmpty())

    vm.clear()
    assertNull(vm.uiState.value.answer)
    assertTrue(vm.uiState.value.history.isEmpty())
  }

  @Test fun `incident classifier view model reclassifies and fetches verified guidance`() {
    val vm = IncidentClassifierViewModel()
    vm.selectSituation(RamisaSafetyEngine.IncidentSituation.MEDICAL_EMERGENCY)
    assertEquals(RamisaSafetyEngine.IncidentDomain.MEDICAL, vm.uiState.value.classification.domain)
    assertEquals(RamisaSafetyEngine.IncidentDomain.MEDICAL, vm.uiState.value.summary.domain)
    assertEquals(RamisaSafetyEngine.IncidentCategory.MEDICAL_ASSISTANCE, vm.uiState.value.summary.category)
    assertTrue(vm.uiState.value.classification.matchedSignals.any { it.contains("selected situation") })

    vm.loadSample("Fake profile is blackmailing me to send bKash for my photos")
    assertEquals(RamisaSafetyEngine.IncidentDomain.CYBER, vm.uiState.value.classification.domain)

    vm.loadGuidanceForDomain()
    val guidance = vm.uiState.value.guidance
    assertNotNull(guidance)
    assertTrue(guidance!!.grounded)
    assertTrue(guidance.citations.isNotEmpty())

    vm.selectSituation(RamisaSafetyEngine.IncidentSituation.MEDICAL_EMERGENCY)
    assertEquals(RamisaSafetyEngine.IncidentDomain.MEDICAL, vm.uiState.value.classification.domain)
    vm.selectSituation(RamisaSafetyEngine.IncidentSituation.MEDICAL_EMERGENCY)
    assertNull(vm.uiState.value.situation)
    vm.updateNote("")
    vm.setTriggerType(TriggerType.JOURNEY_DEVIATION)
    assertEquals(RamisaSafetyEngine.IncidentDomain.ROAD, vm.uiState.value.classification.domain)
  }

  @Test fun `evidence analyzer view model validates adds samples bundles and clears`() {
    var now = 1_700_000_000_000L
    val vm = EvidenceAnalyzerViewModel(clock = { now })
    vm.generateBundle()
    assertNull(vm.uiState.value.bundle)
    assertNotNull(vm.uiState.value.message)

    vm.addDraft()
    assertTrue(vm.uiState.value.items.isEmpty())

    vm.setDraftType(EvidenceType.AUDIO)
    vm.updateDraftLabel("Threat call transcript")
    vm.updateDraftText("Caller demanded OTP and threatened to leak photo")
    vm.addDraft()
    assertEquals(1, vm.uiState.value.items.size)
    assertEquals(EvidenceType.AUDIO, vm.uiState.value.items.single().type)
    assertEquals("", vm.uiState.value.draftLabel)

    now += 1_000L
    vm.addSampleItems()
    assertEquals(4, vm.uiState.value.items.size)
    vm.generateBundle()
    val bundle = vm.uiState.value.bundle
    assertNotNull(bundle)
    assertEquals(4, bundle!!.items.size)
    assertTrue(bundle.shareableText.contains("Threat call transcript"))

    val toRemove = vm.uiState.value.items.first().id
    vm.removeItem(toRemove)
    assertEquals(3, vm.uiState.value.items.size)
    assertNull(vm.uiState.value.bundle)

    vm.clearAll()
    assertTrue(vm.uiState.value.items.isEmpty())
  }

  @Test fun `threat guard Bangla distress detection is discreet and confirmation gated`() = runTest(dispatcher) {
    val vm = ThreatGuardViewModel(RuntimeEnvironment.getApplication())
    vm.loadDistressSample("বাঁচাও, আমাকে ছাড়ো!")
    var state = vm.uiState.value
    assertTrue(state.showDistressConfirmation)
    assertTrue(state.distressResult?.isDistressDetected == true)
    assertTrue((state.distressResult?.matchedPhrases?.size ?: 0) >= 2)
    assertFalse(vm.consumeSosRequest())

    vm.cancelDistressConfirmation()
    state = vm.uiState.value
    assertFalse(state.showDistressConfirmation)
    assertFalse(state.triggeredAutoSos)
    assertFalse(vm.consumeSosRequest())

    vm.loadDistressSample("bachao amake")
    vm.confirmDistressSos()
    state = vm.uiState.value
    assertFalse(state.showDistressConfirmation)
    assertTrue(state.triggeredAutoSos)
    assertTrue(vm.consumeSosRequest())
    assertFalse(vm.consumeSosRequest())

    vm.updateDistressInput("all good here")
    vm.analyzeDistressText()
    assertFalse(vm.uiState.value.showDistressConfirmation)
    assertFalse(vm.uiState.value.distressResult?.isDistressDetected == true)
  }

  @Test fun `journey live location sharing creates message only after manual sharing state`() = runTest(dispatcher) {
    val vm = JourneyViewModel(RuntimeEnvironment.getApplication())
    assertFalse(vm.uiState.value.isLiveSharingEnabled)
    vm.toggleLiveLocationSharing(true)
    val enabled = vm.uiState.value
    assertTrue(enabled.isLiveSharingEnabled)
    assertNotNull(enabled.liveShareUpdatedAtMillis)
    assertTrue(vm.buildLiveShareText().contains("RAMISA LIVE LOCATION SHARE"))

    vm.refreshLiveLocationShare()
    assertTrue(vm.uiState.value.liveShareMessage.contains("RAMISA LIVE LOCATION SHARE"))

    vm.toggleLiveLocationSharing(false)
    val disabled = vm.uiState.value
    assertFalse(disabled.isLiveSharingEnabled)
    assertEquals("", disabled.liveShareMessage)
    assertNull(disabled.liveShareUpdatedAtMillis)
  }

  @Test fun `hazard draft bridge stores and clears multimodal drafts`() {
    val draft = RamisaSafetyEngine.analyzeHazardImageFallback(
      visualTags = listOf("fire", "smoke"),
      hintText = "Karwan Bazar market"
    )
    com.example.features.map.HazardDraftBridge.setDraft(draft)
    assertEquals(draft.suggestedTitle, com.example.features.map.HazardDraftBridge.pendingDraft.value?.suggestedTitle)
    assertEquals(HazardCategory.FIRE_HAZARD, com.example.features.map.HazardDraftBridge.pendingDraft.value?.detectedCategory)
    com.example.features.map.HazardDraftBridge.clear()
    assertNull(com.example.features.map.HazardDraftBridge.pendingDraft.value)
  }

  @Test fun `offline emergency view model builds card safely without network`() = runTest(dispatcher) {
    val vm = com.example.features.safetytools.OfflineEmergencyViewModel(RuntimeEnvironment.getApplication())
    vm.refresh()
    val state = vm.uiState.value
    assertNotNull(state.card)
    assertTrue(state.card.shareText.contains("RAMISA MEDICAL EMERGENCY CARD"))
  }

  @Test fun `disaster alerts bangla copy has proper spacing and invariants hold`() {
    assertFalse(RamisaSafetyEngine.CAN_AUTONOMOUSLY_TRIGGER_SOS)
    assertFalse(RamisaSafetyEngine.CAN_DELAY_SOS)
    val alerts = RamisaSafetyEngine.sampleDisasterAlerts()
    alerts.forEach { alert ->
      assertFalse("Found missing space in Bangla alert ${alert.id}", alert.messageBn.contains("দেখলে৯৯৯"))
    }
    val fireRag = RamisaSafetyEngine.answerVerifiedEmergencyQuery("What should I do if there is a fire in my building?")
    assertTrue(fireRag.grounded)
    assertEquals(listOf("vk_fire"), fireRag.matchedEntries.map { it.id })
  }

  @Test fun `danger map duplicate flow confirms existing report or allows submit anyway`() = runTest(dispatcher) {
    val app = RuntimeEnvironment.getApplication()
    val vm = com.example.features.map.DangerMapViewModel(app)
    val point = org.maplibre.android.geometry.LatLng(23.7508, 90.3910)
    vm.openReportDialog(point)
    vm.submitHazardReport(
      title = "Broken streetlight near corner",
      areaName = "Farmgate",
      observation = "Street is very dark after sunset near footbridge",
      category = HazardCategory.POOR_LIGHTING,
      ttlHours = 24
    )
    Thread.sleep(300)
    // Open again with the same content at the same coordinates to trigger duplicate detection.
    vm.openReportDialog(point)
    vm.submitHazardReport(
      title = "Broken streetlight near corner",
      areaName = "Farmgate",
      observation = "Street is very dark after sunset near footbridge",
      category = HazardCategory.POOR_LIGHTING,
      ttlHours = 24
    )
    Thread.sleep(300)
    val match = vm.uiState.value.duplicateMatch
    assertNotNull("Expected duplicate match for identical nearby report", match)
    vm.confirmDuplicateExisting(match!!.existingReport.id)
    Thread.sleep(300)
    assertNull(vm.uiState.value.duplicateMatch)
    assertTrue(vm.uiState.value.reportSubmissionSuccess)
  }

  private class TestUserDao : UserDao {
    private val profiles = mutableMapOf<String, UserProfileEntity>()
    private val active = MutableStateFlow<UserProfileEntity?>(null)
    override fun getProfile(): Flow<UserProfileEntity?> = active
    override suspend fun getProfileById(id: String): UserProfileEntity? = profiles[id]
    override suspend fun getGuestProfile(): UserProfileEntity? = profiles.values.lastOrNull { it.id.startsWith("guest_") }
    override suspend fun getProfileSync(): UserProfileEntity? = active.value
    override suspend fun saveProfile(profile: UserProfileEntity) {
      profiles[profile.id] = profile
      if (profile.isLoggedIn) active.value = profile
    }
    override suspend fun savePendingProfile(profile: UserProfileEntity) {
      profiles.putIfAbsent(profile.id, profile)
    }
    override suspend fun clearProfile() {
      profiles.replaceAll { _, profile -> profile.copy(isLoggedIn = false) }
      active.value = null
    }
  }
}
