package com.example.features.safetytools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.ai.RamisaSafetyEngine
import com.example.domain.model.EvidenceType
import com.example.domain.model.TriggerType
import com.example.ui.design.FilterChip
import com.example.ui.theme.Ramisa
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Feature 13: AI Emergency Voice-to-Report
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceToReportScreen(
  viewModel: VoiceToReportViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  val scrollState = rememberScrollState()
  var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
  var isListening by remember { mutableStateOf(false) }
  var speechError by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      speechRecognizer?.destroy()
      speechRecognizer = null
    }
  }

  fun startListening() {
    val ctx = context.applicationContext
    if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
      speechError = "Device speech recognition is unavailable. Type the transcript or load a sample — the report generator still works offline."
      return
    }
    speechRecognizer?.destroy()
    val recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
    speechRecognizer = recognizer
    recognizer.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) = Unit
      override fun onBeginningOfSpeech() = Unit
      override fun onRmsChanged(rmsdB: Float) = Unit
      override fun onBufferReceived(buffer: ByteArray?) = Unit
      override fun onEndOfSpeech() { isListening = false }
      override fun onError(error: Int) {
        isListening = false
        speechError = "Speech was not recognised. Type the transcript or load a sample instead."
      }
      override fun onResults(results: Bundle?) {
        isListening = false
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!text.isNullOrBlank()) {
          viewModel.updateTranscript(text)
          speechError = null
        } else {
          speechError = "No speech text returned. Type the transcript or load a sample instead."
        }
      }
      override fun onPartialResults(partialResults: Bundle?) = Unit
      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak the incident details")
    }
    isListening = true
    speechError = null
    runCatching { recognizer.startListening(intent) }.onFailure {
      isListening = false
      speechError = "Could not start speech recognition. Type the transcript or load a sample instead."
    }
  }

  val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) startListening() else {
      speechError = "Microphone permission is needed for voice input. You can still type or load a sample."
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("voice_to_report_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Voice-to-Report",
        subtitle = "Spoken incident → structured draft report",
        onNavigateBack = onNavigateBack
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(scrollState).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Say or type what happened", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Uses on-device speech recognition when available. If it is unavailable or offline, type the transcript or load a Bangla/English sample. No paid API key is required.",
            style = MaterialTheme.typography.bodySmall
          )
          OutlinedTextField(
            value = state.transcript,
            onValueChange = viewModel::updateTranscript,
            label = { Text("Incident transcript (Bangla, Banglish or English)") },
            placeholder = { Text("e.g. A man followed me near Shahbagh bus stop and threatened me...") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().testTag("input_voice_transcript")
          )
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
                if (granted) startListening() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
              },
              modifier = Modifier.weight(1f).testTag("btn_voice_listen")
            ) {
              Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(4.dp))
              Text(if (isListening) "Listening…" else "Speak")
            }
            OutlinedButton(
              onClick = viewModel::useCurrentLocation,
              enabled = !state.isLocating,
              modifier = Modifier.weight(1f).testTag("btn_voice_gps")
            ) { Text(if (state.isLocating) "Locating…" else "Add GPS") }
          }
          speechError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
          state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = viewModel::loadEnglishSample, modifier = Modifier.weight(1f).testTag("btn_voice_sample_en")) {
              Text("English sample")
            }
            TextButton(onClick = viewModel::loadBanglaSample, modifier = Modifier.weight(1f).testTag("btn_voice_sample_bn")) {
              Text("বাংলা নমুনা")
            }
          }
          Button(
            onClick = viewModel::generateReport,
            modifier = Modifier.fillMaxWidth().testTag("btn_voice_generate")
          ) { Text("Generate structured report") }
        }
      }

      state.report?.let { report ->
        Card(
          Modifier.fillMaxWidth().testTag("card_voice_report"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Structured incident draft", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Category: ${report.categoryEn} (${report.categoryBn}) · Domain: ${report.domainName}", fontWeight = FontWeight.SemiBold)
            Text("Time: ${report.formattedTime}", style = MaterialTheme.typography.bodySmall)
            Text("Location: ${report.locationText}", style = MaterialTheme.typography.bodySmall)
            Text("Summary: ${report.summary}", style = MaterialTheme.typography.bodySmall)
            Text("Involved details:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            report.involvedDetails.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Text("Recommended actions:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            report.recommendedActions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Text(
              "Draft only — review and edit before attaching to SOS or sharing.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { copyPlainText(context, "Voice incident report", report.reportText) },
                modifier = Modifier.weight(1f).testTag("btn_voice_copy_report")
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Copy")
              }
              Button(
                onClick = {
                  sharePlainText(context, "Share incident report", "RAMISA Voice-to-Report", report.reportText)
                },
                modifier = Modifier.weight(1f).testTag("btn_voice_share_report")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Share")
              }
            }
          }
        }
      }

      if (onOpenSos != null) {
        Button(
          onClick = onOpenSos,
          colors = ButtonDefaults.buttonColors(containerColor = Ramisa.signals.alarm, contentColor = Ramisa.signals.onAlarm),
          modifier = Modifier.fillMaxWidth().testTag("btn_voice_open_sos")
        ) { Text("Open SOS (review before sending)") }
      }
      Text(
        "Voice-to-report is a drafting helper. It never sends an SOS, SMS, or call on its own.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 14: AI Multimodal Hazard Detection
// ---------------------------------------------------------------------------

private val multimodalSuggestedTags = listOf(
  "fire", "smoke", "flood", "water", "pothole", "broken road", "open manhole",
  "streetlight", "electric wire", "garbage", "dark", "harassment", "construction"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultimodalHazardScreen(
  viewModel: MultimodalHazardViewModel,
  onNavigateBack: () -> Unit,
  onOpenHazardMap: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
    if (uri != null) {
      runCatching {
        val resolver = context.contentResolver
        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
        val bitmap = resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
        if (bitmap != null) {
          var rSum = 0L
          var gSum = 0L
          var bSum = 0L
          var lumSum = 0.0
          var count = 0
          val stepX = (bitmap.width / 40).coerceAtLeast(1)
          val stepY = (bitmap.height / 40).coerceAtLeast(1)
          var y = 0
          while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
              val pixel = bitmap.getPixel(x, y)
              val r = (pixel shr 16) and 0xFF
              val g = (pixel shr 8) and 0xFF
              val b = pixel and 0xFF
              rSum += r
              gSum += g
              bSum += b
              lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
              count++
              x += stepX
            }
            y += stepY
          }
          bitmap.recycle()
          if (count > 0) {
            val r = (rSum / count).toInt().coerceIn(0, 255)
            val g = (gSum / count).toInt().coerceIn(0, 255)
            val b = (bSum / count).toInt().coerceIn(0, 255)
            val hex = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
            val brightness = (lumSum / count).toFloat()
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "picked-image"
            viewModel.setPickedImageInfo(name, hex, brightness)
          }
        }
      }.onFailure {
        // The visual tag/Hex fallback path remains available even if image decoding fails.
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("multimodal_hazard_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Multimodal Hazard Detection",
        subtitle = "Offline image cues + text → suggested report",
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
          Text("Visual / text cues", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Works without API keys: pick a photo for on-device color and brightness heuristics, or describe visual cues. Results are low-confidence suggestions for human review only.",
            style = MaterialTheme.typography.bodySmall
          )
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { imagePicker.launch("image/*") },
              modifier = Modifier.weight(1f).testTag("btn_mm_pick_image")
            ) { Text("Pick photo") }
            OutlinedButton(
              onClick = viewModel::reset,
              modifier = Modifier.weight(1f).testTag("btn_mm_reset")
            ) { Text("Reset") }
          }
          if (state.pickedImageName.isNotBlank()) {
            Text("Photo: ${state.pickedImageName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Text(
              "On-device average color ${state.averageColorHex.ifBlank { "n/a" }} · brightness ${
                state.brightness?.let { String.format(Locale.US, "%.2f", it) } ?: "n/a"
              }",
              style = MaterialTheme.typography.bodySmall
            )
          }
          state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
          Text("Tap visual tags you can see", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(multimodalSuggestedTags) { tag ->
              FilterChip(
                selected = tag in state.visualTags,
                onClick = { viewModel.toggleVisualTag(tag) },
                label = { Text(tag) },
                modifier = Modifier.testTag("chip_mm_${tag.replace(' ', '_')}")
              )
            }
          }
          if (state.visualTags.isNotEmpty()) {
            Text("Selected: ${state.visualTags.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
          }
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = state.customTag,
              onValueChange = viewModel::updateCustomTag,
              label = { Text("Add custom tag") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("input_mm_custom_tag")
            )
            IconButton(
              onClick = viewModel::addCustomTag,
              modifier = Modifier.testTag("btn_mm_add_tag")
            ) { Icon(Icons.Default.Add, contentDescription = "Add tag") }
          }
          OutlinedTextField(
            value = state.hintText,
            onValueChange = viewModel::updateHintText,
            label = { Text("Describe the hazard or exact location") },
            placeholder = { Text("e.g. Deep open manhole beside Dhanmondi 27 footpath at night") },
            modifier = Modifier.fillMaxWidth().testTag("input_mm_hint")
          )
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = state.averageColorHex,
              onValueChange = viewModel::updateAverageColorHex,
              label = { Text("Color hex") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("input_mm_color")
            )
            OutlinedTextField(
              value = state.brightness?.let { String.format(Locale.US, "%.2f", it) } ?: "",
              onValueChange = viewModel::updateBrightness,
              label = { Text("Brightness 0-1") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("input_mm_brightness")
            )
          }
          Button(
            onClick = viewModel::analyze,
            modifier = Modifier.fillMaxWidth().testTag("btn_mm_analyze")
          ) { Text("Analyze hazard cues locally") }
        }
      }

      state.result?.let { result ->
        Card(
          Modifier.fillMaxWidth().testTag("card_mm_result"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Suggested hazard classification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${result.hazardLabelEn} (${result.hazardLabelBn}) · confidence ${(result.confidence * 100).roundToInt()}%",
              fontWeight = FontWeight.SemiBold)
            Text("Suggested title: ${result.suggestedTitle}", style = MaterialTheme.typography.bodySmall)
            Text("Suggested observation: ${result.suggestedObservation}", style = MaterialTheme.typography.bodySmall)
            Text("Suggested TTL: ${result.suggestedTtlHours} hours · Human review required: ${result.requiresHumanReview}",
              style = MaterialTheme.typography.bodySmall)
            Text("Signals: ${result.indicators.joinToString("; ")}", style = MaterialTheme.typography.bodySmall)
            Text(result.methodology, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val shareText = "Suggested hazard: ${result.suggestedTitle}\nCategory: ${result.hazardLabelEn}\n" +
              "Observation: ${result.suggestedObservation}\nArea hint: ${result.suggestedArea.ifBlank { "Not set" }}\n" +
              "Review before submitting. Generated on-device by RAMISA."
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { copyPlainText(context, "Suggested hazard", shareText) },
                modifier = Modifier.weight(1f).testTag("btn_mm_copy")
              ) { Text("Copy suggestion") }
              if (onOpenHazardMap != null) {
                Button(
                  onClick = {
                    com.example.features.map.HazardDraftBridge.setDraft(result)
                    onOpenHazardMap()
                  },
                  modifier = Modifier.weight(1f).testTag("btn_mm_open_map")
                ) { Text("Open safety map") }
              }
            }
          }
        }
      }
      Text(
        "Image heuristics are not object detection and cannot prove a hazard. Confirm every report manually on the safety map.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 15: AI Emergency Assistant (Verified RAG)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifiedAssistantScreen(
  viewModel: VerifiedAssistantViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("verified_assistant_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "Verified Emergency Assistant",
        subtitle = "Source-attributed guidance only",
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
          Text("Ask about emergencies, first aid, rights, or support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Answers come only from RAMISA's reviewed knowledge base with sources. No outside or invented claims are added. For immediate danger call 999.",
            style = MaterialTheme.typography.bodySmall
          )
          OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::updateQuery,
            label = { Text("Your emergency question") },
            placeholder = { Text("e.g. How do I stop severe bleeding?") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().testTag("input_assistant_query")
          )
          Button(
            onClick = { viewModel.ask() },
            enabled = state.query.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("btn_assistant_ask")
          ) { Text("Ask verified assistant") }
        }
      }

      Text("Suggested questions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VerifiedAssistantViewModel.SUGGESTED_QUESTIONS.forEachIndexed { index, question ->
          OutlinedButton(
            onClick = { viewModel.askSuggested(index) },
            modifier = Modifier.fillMaxWidth().testTag("btn_assistant_suggestion_$index")
          ) { Text(question, style = MaterialTheme.typography.bodySmall) }
        }
      }

      state.answer?.let { answer ->
        Card(
          Modifier.fillMaxWidth().testTag("card_assistant_answer"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Verified answer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
              Text(
                if (answer.grounded) "Grounded in verified sources" else "No verified match",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
              )
            }
            Text(answer.answerText, style = MaterialTheme.typography.bodySmall)
            if (answer.citations.isNotEmpty()) {
              Text("Sources", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              answer.citations.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall) }
            }
            Text(answer.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  val text = answer.answerText + "\n\nSources:\n" + answer.citations.joinToString("\n") { "• $it" }
                  copyPlainText(context, "Verified assistant answer", text)
                },
                modifier = Modifier.weight(1f).testTag("btn_assistant_copy")
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Copy")
              }
              Button(
                onClick = {
                  val text = answer.answerText + "\n\nSources:\n" + answer.citations.joinToString("\n") { "• $it" }
                  sharePlainText(context, "Share verified answer", "RAMISA Verified Emergency Assistant", text)
                },
                modifier = Modifier.weight(1f).testTag("btn_assistant_share")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Share")
              }
            }
          }
        }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 16: AI Incident Classification
// ---------------------------------------------------------------------------

private val classifierSamples = listOf(
  "I cut my hand badly and blood is not stopping",
  "CNG driver took a lonely route and threatened me with a rod",
  "There is fire smoke coming from the shop next to my building",
  "Bus and truck collided on the highway, someone is injured",
  "Fake profile is blackmailing me to send bKash for my photos"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentClassifierScreen(
  viewModel: IncidentClassifierViewModel,
  onNavigateBack: () -> Unit,
  onOpenSos: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("incident_classifier_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "AI Incident Classification",
        subtitle = "Transparent 5-domain triage & summary",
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
          Text("Classify your situation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Deterministic keywords + situation tags classify the incident into Medical, Physical, Environmental, Road, or Cyber domains and prepare a draft summary. It never triggers or blocks SOS.",
            style = MaterialTheme.typography.bodySmall
          )
          Text("Situation (optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RamisaSafetyEngine.IncidentSituation.entries) { situation ->
              FilterChip(
                selected = state.situation == situation,
                onClick = { viewModel.selectSituation(situation) },
                label = { Text(situation.labelEn, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("chip_classifier_${situation.name.lowercase()}")
              )
            }
          }
          OutlinedTextField(
            value = state.note,
            onValueChange = viewModel::updateNote,
            label = { Text("Describe what is happening") },
            placeholder = { Text("Include injuries, hazards, or threats in English/Bangla/Banglish") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("input_classifier_note")
          )
          Text("Trigger context", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TriggerType.entries) { trigger ->
              FilterChip(
                selected = state.triggerType == trigger,
                onClick = { viewModel.setTriggerType(trigger) },
                label = { Text(trigger.name.replace('_', ' ').lowercase(Locale.US), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("chip_classifier_trigger_${trigger.name.lowercase()}")
              )
            }
          }
          Text("Try an example", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            classifierSamples.forEachIndexed { index, sample ->
              OutlinedButton(
                onClick = { viewModel.loadSample(sample) },
                modifier = Modifier.fillMaxWidth().testTag("btn_classifier_sample_$index")
              ) { Text(sample, style = MaterialTheme.typography.bodySmall) }
            }
          }
        }
      }

      Card(
        Modifier.fillMaxWidth().testTag("card_classifier_result"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Classification result", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("Domain: ${state.classification.domainLabelEn} / ${state.classification.domainLabelBn}",
            fontWeight = FontWeight.Bold)
          Text("Incident category: ${state.summary.categoryLabel}", style = MaterialTheme.typography.bodyMedium)
          Text("Matched signals:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          state.classification.matchedSignals.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
          Text(state.classification.transparentReasoning, style = MaterialTheme.typography.bodySmall)
          Text("Classification basis: ${state.summary.transparentBasis}", style = MaterialTheme.typography.labelSmall)
          Text("Draft SMS summary: ${state.summary.conciseSmsSummary}", style = MaterialTheme.typography.bodySmall)
          Text("Suggested guidance IDs: ${state.summary.suggestedGuidanceIds.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { copyPlainText(context, "Incident summary", state.summary.detailedSummary) },
              modifier = Modifier.weight(1f).testTag("btn_classifier_copy")
            ) { Text("Copy summary") }
            Button(
              onClick = viewModel::loadGuidanceForDomain,
              modifier = Modifier.weight(1f).testTag("btn_classifier_guidance")
            ) { Text("Get guidance") }
          }
        }
      }

      state.guidance?.let { guidance ->
        Card(Modifier.fillMaxWidth().testTag("card_classifier_guidance")) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Verified first steps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(guidance.answerText, style = MaterialTheme.typography.bodySmall)
            if (guidance.citations.isNotEmpty()) {
              guidance.citations.forEach { Text("Source: $it", style = MaterialTheme.typography.labelSmall) }
            }
          }
        }
      }

      if (onOpenSos != null) {
        Button(
          onClick = onOpenSos,
          colors = ButtonDefaults.buttonColors(containerColor = Ramisa.signals.alarm, contentColor = Ramisa.signals.onAlarm),
          modifier = Modifier.fillMaxWidth().testTag("btn_classifier_open_sos")
        ) { Text("Open SOS with this context") }
      }
      Text(
        "Advisory classification only. It does not delay, block, or autonomously send SOS.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.height(20.dp))
    }
  }
}

// ---------------------------------------------------------------------------
// Feature 18: AI Evidence Analysis & Organizer
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceAnalyzerScreen(
  viewModel: EvidenceAnalyzerViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  val bundle = state.bundle
  var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
  var isListening by remember { mutableStateOf(false) }
  var mediaNote by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      speechRecognizer?.destroy()
      speechRecognizer = null
    }
  }

  fun startAudioTranscription() {
    val ctx = context.applicationContext
    if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
      mediaNote = "Device speech recognition is unavailable. Paste or type the audio transcript below."
      return
    }
    speechRecognizer?.destroy()
    val recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
    speechRecognizer = recognizer
    recognizer.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) = Unit
      override fun onBeginningOfSpeech() = Unit
      override fun onRmsChanged(rmsdB: Float) = Unit
      override fun onBufferReceived(buffer: ByteArray?) = Unit
      override fun onEndOfSpeech() { isListening = false }
      override fun onError(error: Int) {
        isListening = false
        mediaNote = "Could not transcribe audio. Paste or type the transcript below."
      }
      override fun onResults(results: Bundle?) {
        isListening = false
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!text.isNullOrBlank()) {
          viewModel.setDraftType(EvidenceType.AUDIO)
          if (state.draftLabel.isBlank()) viewModel.updateDraftLabel("Voice transcript")
          viewModel.updateDraftText(text)
          mediaNote = "Audio transcribed on-device. Review and edit before adding."
        } else {
          mediaNote = "No speech detected. Try again or type the transcript manually."
        }
      }
      override fun onPartialResults(partialResults: Bundle?) = Unit
      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak evidence details to transcribe")
    }
    isListening = true
    mediaNote = null
    runCatching { recognizer.startListening(intent) }.onFailure {
      isListening = false
      mediaNote = "Could not start speech recognition. Paste or type the transcript below."
    }
  }

  val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) startAudioTranscription() else {
      mediaNote = "Microphone permission is needed to transcribe audio. You can still type or paste text."
    }
  }

  val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
    if (uri != null) {
      runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, boundsOpts) }
        val width = boundsOpts.outWidth.coerceAtLeast(0)
        val height = boundsOpts.outHeight.coerceAtLeast(0)
        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bitmap = resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
        var hex = "n/a"
        var brightnessText = "n/a"
        if (bitmap != null) {
          var rSum = 0L; var gSum = 0L; var bSum = 0L; var lumSum = 0.0; var count = 0
          val stepX = (bitmap.width / 32).coerceAtLeast(1)
          val stepY = (bitmap.height / 32).coerceAtLeast(1)
          var y = 0
          while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
              val pixel = bitmap.getPixel(x, y)
              val r = (pixel shr 16) and 0xFF
              val g = (pixel shr 8) and 0xFF
              val b = pixel and 0xFF
              rSum += r; gSum += g; bSum += b
              lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
              count++
              x += stepX
            }
            y += stepY
          }
          bitmap.recycle()
          if (count > 0) {
            hex = String.format(
              Locale.US, "#%02X%02X%02X",
              (rSum / count).toInt().coerceIn(0, 255),
              (gSum / count).toInt().coerceIn(0, 255),
              (bSum / count).toInt().coerceIn(0, 255)
            )
            brightnessText = String.format(Locale.US, "%.2f", (lumSum / count).toFloat())
          }
        }
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "evidence-photo"
        viewModel.setDraftType(EvidenceType.IMAGE)
        viewModel.updateDraftLabel("Photo evidence: $name")
        val existingText = state.draftText.trim()
        val metadata = "Image file: $name | Resolution: ${width}x${height} | Avg color: $hex | Brightness: $brightnessText"
        viewModel.updateDraftText(if (existingText.isBlank()) metadata else "$metadata\n$existingText")
        mediaNote = "Photo metadata extracted on-device. Add a short description of what the image shows."
      }.onFailure {
        mediaNote = "Could not inspect selected photo. You can still describe it manually."
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("evidence_analyzer_screen"),
    topBar = {
      SafetyToolTopBar(
        title = "AI Evidence Analysis",
        subtitle = "Categorize & bundle evidence locally",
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
          Text("Add evidence item", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "Transcribe spoken audio, pick a photo for on-device metadata extraction, or paste text notes. Analysis categorizes each item and creates a shareable evidence bundle.",
            style = MaterialTheme.typography.bodySmall
          )
          Text("Evidence type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EvidenceType.entries) { type ->
              FilterChip(
                selected = state.draftType == type,
                onClick = { viewModel.setDraftType(type) },
                label = { Text(type.labelEn) },
                modifier = Modifier.testTag("chip_evidence_${type.name.lowercase()}")
              )
            }
          }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
                if (granted) startAudioTranscription() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
              },
              modifier = Modifier.weight(1f).testTag("btn_evidence_transcribe_audio")
            ) {
              Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(4.dp))
              Text(if (isListening) "Listening…" else "Transcribe audio", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
              onClick = { imagePicker.launch("image/*") },
              modifier = Modifier.weight(1f).testTag("btn_evidence_pick_photo")
            ) {
              Text("Pick photo", style = MaterialTheme.typography.labelSmall)
            }
          }
          mediaNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
          OutlinedTextField(
            value = state.draftLabel,
            onValueChange = viewModel::updateDraftLabel,
            label = { Text("Label (e.g. Threat voicemail / screenshot / witness note)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_evidence_label")
          )
          OutlinedTextField(
            value = state.draftText,
            onValueChange = viewModel::updateDraftText,
            label = { Text("Extracted text / description") },
            placeholder = { Text("Paste transcript or describe what the photo/audio shows") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("input_evidence_text")
          )
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = viewModel::addSampleItems,
              modifier = Modifier.weight(1f).testTag("btn_evidence_load_samples")
            ) { Text("Load samples") }
            Button(
              onClick = viewModel::addDraft,
              modifier = Modifier.weight(1f).testTag("btn_evidence_add")
            ) { Text("Add item") }
          }
          state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
      }

      if (state.items.isNotEmpty()) {
        Text("Evidence items (${state.items.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        state.items.forEach { item ->
          Card(Modifier.fillMaxWidth().testTag("card_evidence_item_${item.id}")) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${item.type.labelEn} · ${item.label}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                if (item.extractedText.isNotBlank()) {
                  Text(item.extractedText, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                }
              }
              IconButton(
                onClick = { viewModel.removeItem(item.id) },
                modifier = Modifier.testTag("btn_evidence_remove_${item.id}")
              ) { Icon(Icons.Default.Delete, contentDescription = "Remove evidence item") }
            }
          }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = viewModel::clearAll,
            modifier = Modifier.weight(1f).testTag("btn_evidence_clear")
          ) { Text("Clear all") }
          Button(
            onClick = viewModel::generateBundle,
            modifier = Modifier.weight(1f).testTag("btn_evidence_generate")
          ) { Text("Generate bundle") }
        }
      }

      bundle?.let { result ->
        Card(
          Modifier.fillMaxWidth().testTag("card_evidence_bundle"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Structured evidence bundle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${result.items.size} item(s) organized chronologically · ${result.suggestedFileName}",
              style = MaterialTheme.typography.bodySmall)
            result.items.forEach { item ->
              Column {
                Text("${item.formattedTime} · ${item.type.labelEn} · ${item.label}", fontWeight = FontWeight.SemiBold,
                  style = MaterialTheme.typography.bodySmall)
                Text("Category: ${item.category} · Tags: ${item.tags.joinToString(", ")}",
                  style = MaterialTheme.typography.labelSmall)
                Text(item.summaryLine, style = MaterialTheme.typography.labelSmall)
              }
            }
            Text(
              "Review and redact personal information before sharing with authorities or trusted contacts.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { copyPlainText(context, "Evidence bundle", result.shareableText) },
                modifier = Modifier.weight(1f).testTag("btn_evidence_copy_bundle")
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Copy")
              }
              Button(
                onClick = {
                  sharePlainText(context, "Share evidence bundle", "RAMISA Evidence Bundle", result.shareableText)
                },
                modifier = Modifier.weight(1f).testTag("btn_evidence_share_bundle")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Share")
              }
            }
          }
        }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}
