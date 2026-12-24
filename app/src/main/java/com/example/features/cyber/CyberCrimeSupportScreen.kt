package com.example.features.cyber

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ai.RamisaSafetyEngine
import com.example.ui.design.FilterChip
import com.example.ui.theme.PinkContainer
import com.example.ui.theme.PinkPrimary
import com.example.ui.theme.PinkPrimaryDark

/**
 * Unified CyberGuard workflow covering phishing, blackmail, impersonation,
 * and cyberbullying/doxing in a single deterministic analysis pipeline.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CyberCrimeSupportScreen(
  viewModel: CyberCrimeViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val uiState by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "CyberGuard Threat Analysis",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
              text = "Phishing, blackmail, impersonation & harassment triage",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onBackground,
          navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
      )
    },
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background
  ) { paddingValues ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item {
        AnimatedVisibility(visible = uiState.feedbackMessage != null) {
          uiState.feedbackMessage?.let { msg ->
            Surface(
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              shape = RoundedCornerShape(10.dp),
              color = PinkContainer
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = msg,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = PinkPrimaryDark,
                  modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.clearFeedback() }) {
                  Text("Dismiss", color = PinkPrimary)
                }
              }
            }
          }
        }
      }

      // STEP 1: UNIFIED THREAT INPUT & SIGNALS
      item {
        Card(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text(
              text = "STEP 1 · UNIFIED THREAT ANALYSIS",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
              color = PinkPrimary
            )
            Text(
              text = "Check any observed signs and paste the suspicious message, link, or profile details.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              RamisaSafetyEngine.CyberSignalFlag.entries.forEach { flag ->
                FilterChip(
                  selected = flag in uiState.selectedSignals,
                  onClick = { viewModel.toggleSignal(flag) },
                  label = { Text(flag.labelEn, fontSize = 12.sp) }
                )
              }
            }

            OutlinedTextField(
              value = uiState.suspiciousInput,
              onValueChange = viewModel::updateSuspiciousInput,
              label = { Text("Suspicious message, link/URL, or fake account handle") },
              placeholder = { Text("e.g. Link asking for bKash OTP, threat to viral photos, cloned profile URL...") },
              modifier = Modifier.fillMaxWidth().testTag("input_cyber_category")
            )

            OutlinedTextField(
              value = uiState.incidentNotes,
              onValueChange = viewModel::updateIncidentNotes,
              label = { Text("Additional timeline or context (optional)") },
              modifier = Modifier.fillMaxWidth().testTag("input_cyber_notes")
            )

            Button(
              onClick = { viewModel.analyzeThreat() },
              colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("btn_generate_complaint")
            ) {
              Icon(imageVector = Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Analyze Threat & Prepare Action Plan", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // STEP 2: UNIFIED ANALYSIS RESULT & EVIDENCE CHECKLIST
      uiState.assessment?.let { result ->
        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("card_cyber_assessment"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PinkContainer.copy(alpha = 0.65f))
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Text(
                text = "STEP 2 · COHERENT TRIAGE & ACTIONS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = PinkPrimaryDark
              )

              if (result.detectedCategories.isEmpty()) {
                Text(
                  "No specific phishing, extortion, impersonation, or harassment pattern matched yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold
                )
              } else {
                Text(
                  text = "Detected: " + result.detectedCategories.joinToString(" • ") { it.titleEn },
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = PinkPrimaryDark
                )
              }

              if (result.urgencyLevel.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = PinkPrimary.copy(alpha = 0.12f)) {
                  Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "Urgency: ${result.urgencyLevel}",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = PinkPrimaryDark
                    )
                    if (result.urgencyGuidance.isNotBlank()) {
                      Text(
                        text = result.urgencyGuidance,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                      )
                    }
                  }
                }
              }

              if (result.matchedIndicators.isNotEmpty()) {
                Text("Why flagged (transparent signals):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                result.matchedIndicators.forEachIndexed { index, signal ->
                  Text("• $signal", style = MaterialTheme.typography.bodySmall)
                  result.indicatorExplanations.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { explanation ->
                    Text(
                      text = "  ↳ $explanation",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }

              HorizontalDivider()

              Text("Immediate actions:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              result.immediateActions.forEachIndexed { idx, action ->
                Text("${idx + 1}. $action", style = MaterialTheme.typography.bodySmall)
              }

              HorizontalDivider()

              Text("Evidence preservation checklist:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              result.preservationChecklist.forEachIndexed { idx, itemText ->
                Row(
                  modifier = Modifier.fillMaxWidth().clickable { viewModel.toggleChecklistItem(idx) },
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Checkbox(
                    checked = idx in uiState.checkedChecklistIndices,
                    onCheckedChange = { viewModel.toggleChecklistItem(idx) }
                  )
                  Text(itemText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
              }

              Text(
                text = result.transparentMethodology,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("RAMISA Cyber Evidence", result.evidencePacketSummary))
                    Toast.makeText(context, "Evidence packet copied", Toast.LENGTH_SHORT).show()
                  },
                  modifier = Modifier.weight(1f).testTag("btn_copy_cyber_packet")
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Copy Packet")
                }
                Button(
                  onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "RAMISA Cyber Incident Evidence Packet")
                      putExtra(Intent.EXTRA_TEXT, result.evidencePacketSummary)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share cyber evidence"))
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Share")
                }
              }
            }
          }
        }
      }

      // STEP 3: OFFICIAL PCSW / CYBER DESK HOTLINES
      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("card_pcsw_direct"),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = PinkContainer),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(PinkPrimary),
                contentAlignment = Alignment.Center
              ) {
                Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = Color.White)
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "STEP 3 · OFFICIAL BANGLADESH POLICE DESK",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                  color = PinkPrimaryDark
                )
                Text(
                  text = "Police Cyber Support for Women",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:01320000888"))) },
                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("btn_call_pcsw")
              ) {
                Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Call 01320000888", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = {
                  val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:cybersupport.women@police.gov.bd")
                    putExtra(Intent.EXTRA_SUBJECT, "[Urgent] Cyber Harassment Complaint Report")
                    uiState.assessment?.evidencePacketSummary?.let { putExtra(Intent.EXTRA_TEXT, it) }
                  }
                  context.startActivity(intent)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("btn_email_pcsw")
              ) {
                Icon(imageVector = Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Email PCSW", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      items(uiState.resources) { res ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(res.organization, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(res.organizationBengali, style = MaterialTheme.typography.bodySmall, color = PinkPrimary)
              }
              Surface(shape = RoundedCornerShape(6.dp), color = PinkContainer) {
                Text(
                  text = res.category,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = PinkPrimaryDark,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            res.guideSteps.forEach { step ->
              Text(step, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              OutlinedButton(
                onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${res.hotline}"))) },
                shape = RoundedCornerShape(8.dp)
              ) {
                Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Hotline ${res.hotline}", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(30.dp)) }
    }
  }
}
