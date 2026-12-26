package com.example.ui.patterns

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import com.example.ui.design.LinkState
import com.example.ui.design.SoftDivider
import com.example.ui.design.StatusLine
import com.example.ui.design.digits
import com.example.ui.design.draftEdge
import com.example.ui.theme.Alarm
import com.example.ui.theme.AlarmDeep
import com.example.ui.theme.Hairline
import com.example.ui.theme.Mood
import com.example.ui.theme.Plum
import com.example.ui.theme.Ramisa
import com.example.ui.theme.Sky
import com.example.ui.theme.SkyState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Stateless screens shared by several features. Pass data in, wire the callbacks.
 * docs/DESIGN.md lists which feature uses which.
 */

// ── Medical emergency mode ─────────────────────────────────────────────────────────────

data class MedicalCard(val name: String, val age: String, val bloodGroup: String, val allergies: String, val medicines: String, val conditions: String, val notes: String = "")

/** Read by a stranger, at arm's length, possibly on a cracked screen. Both languages, always. */
@Composable
fun MedicalCardFace(card: MedicalCard, modifier: Modifier = Modifier) {
  Column(modifier.fillMaxWidth().background(Color.White)) {
    Column(Modifier.fillMaxWidth().background(Alarm).padding(20.dp)) {
      Text("রক্তের গ্রুপ  Blood group", style = MaterialTheme.typography.titleMedium, color = Color.White)
      if (card.bloodGroup.isBlank() || card.bloodGroup.equals("unknown", ignoreCase = true)) Text("জানা নেই  Not recorded", style = MaterialTheme.typography.headlineLarge, color = Color.White)
      else Text(card.bloodGroup, style = MaterialTheme.typography.displayLarge.copy(fontSize = 112.sp, lineHeight = 116.sp), color = Color.White)
      Text(listOf(card.name, card.age).filter { it.isNotBlank() }.joinToString(", "), style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
    Column(Modifier.padding(horizontal = 20.dp)) {
      listOf(
        "অ্যালার্জি  Allergies" to card.allergies,
        "ওষুধ  Medicines" to card.medicines,
        "রোগ  Conditions" to card.conditions,
        "নোট  Notes" to card.notes
      ).filterIndexed { i, (_, value) -> i < 3 || value.isNotBlank() }.forEachIndexed { i, (label, value) ->
        if (i > 0) HorizontalDivider(color = Hairline)
        Column(Modifier.padding(vertical = 14.dp)) {
          Text(label, style = MaterialTheme.typography.labelLarge, color = AlarmDeep)
          Text(value.ifBlank { "জানা নেই  Not recorded" }, style = MaterialTheme.typography.headlineSmall, color = Plum)
        }
      }
    }
  }
}

// ── Fire and disaster alerts ───────────────────────────────────────────────────────────

/**
 * [flags] is the Cyclone Preparedness Programme's own signal, which coastal communities already
 * read from a pole: 1 a storm may come, 2 danger, 3 go to the shelter. Show flags ONLY for an
 * official cyclone signal. For fire, flood or anything else pass 0; inventing flags would dilute
 * a sign people stake their lives on.
 */
data class DisasterNotice(val headline: String, val area: String, val source: String, val issued: String, val steps: List<String>, val flags: Int = 0)

@Composable
fun DisasterLayout(notice: DisasterNotice, isBangla: Boolean, modifier: Modifier = Modifier, onShelter: () -> Unit = {}, onTellPeople: () -> Unit = {}) {
  Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF1F2458), Color(0xFF3F4A92)))).padding(20.dp)) {
        if (notice.flags in 1..3) SignalFlags(notice.flags, Modifier.fillMaxWidth().height(190.dp).clearAndSetSemantics {
          contentDescription = if (isBangla) "${notice.flags.digits(true)}টি পতাকা" else "${notice.flags} signal flags"
        })
        Text(notice.headline, style = MaterialTheme.typography.displaySmall, color = Color.White, modifier = Modifier.padding(top = 14.dp).semantics { heading() })
        Text(notice.area, style = MaterialTheme.typography.titleMedium, color = Color(0xFFFFD7E6), modifier = Modifier.padding(top = 6.dp))
      }
      Column(Modifier.padding(20.dp)) {
        notice.steps.forEachIndexed { i, step ->
          Text(step, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 10.dp))
          if (i < notice.steps.lastIndex) SoftDivider()
        }
        Button(onClick = onShelter, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 60.dp)) {
          Text(if (isBangla) "কাছের আশ্রয়কেন্দ্র" else "Find the nearest shelter", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(onClick = onTellPeople, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 56.dp)) {
          Text(if (isBangla) "আমার মানুষকে জানান" else "Tell my people", style = MaterialTheme.typography.titleSmall)
        }
        Text("${notice.source}, ${notice.issued}", style = MaterialTheme.typography.bodySmall, color = Ramisa.signals.ink2, modifier = Modifier.padding(top = 16.dp))
      }
    }
  }
}

/** One pole, up to three red flags, stacked as they are flown. */
@Composable
private fun SignalFlags(count: Int, modifier: Modifier) {
  Canvas(modifier) {
    val pole = size.width * 0.16f
    drawLine(Color.White, Offset(pole, 0f), Offset(pole, size.height), 6.dp.toPx())
    val slot = size.height / 3f
    val h = slot * 0.84f
    val w = minOf(size.width * 0.52f, h * 2.6f)
    repeat(count) { i ->
      val top = i * slot + slot * 0.04f
      val flag = Path().apply {
        moveTo(pole, top)
        cubicTo(pole + w * 0.35f, top - h * 0.14f, pole + w * 0.6f, top + h * 0.22f, pole + w, top + h * 0.06f)
        lineTo(pole + w, top + h * 1.0f)
        cubicTo(pole + w * 0.6f, top + h * 1.14f, pole + w * 0.35f, top + h * 0.78f, pole, top + h * 0.94f)
        close()
      }
      drawPath(flag, Color(0xFFFF3352))
    }
    drawCircle(Color.White, 6.dp.toPx(), Offset(pole, 4.dp.toPx()))
  }
}

// ── Scam, threat, evidence, voice report, photo hazard: everything AI drafts ───────────

/** [quote] is copied from the person's own message, so they can check the reasoning themselves. */
data class Finding(val quote: String, val why: String)

/**
 * Anything AI wrote sits inside a dashed edge. It looks provisional because it is. When the person
 * confirms it, the edge turns solid.
 */
@Composable
fun DraftLayout(
  title: String, original: String, findings: List<Finding>, advice: String, confirmed: Boolean, isBangla: Boolean,
  confirmLabel: String, modifier: Modifier = Modifier, onConfirm: () -> Unit = {}, onReject: () -> Unit = {}
) {
  val signals = Ramisa.signals
  Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
      Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
      Text(original, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large).padding(18.dp))
      Column(
        Modifier.fillMaxWidth()
          .background(if (confirmed) MaterialTheme.colorScheme.surfaceVariant else signals.attentionWash, MaterialTheme.shapes.large)
          .draftEdge(confirmed, if (confirmed) MaterialTheme.colorScheme.primary else signals.attention)
          .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(
          if (confirmed) { if (isBangla) "আপনি নিশ্চিত করেছেন" else "Confirmed by you" } else { if (isBangla) "AI-এর খসড়া। ভুল হতে পারে।" else "AI draft. It can be wrong." },
          style = MaterialTheme.typography.labelLarge, color = if (confirmed) MaterialTheme.colorScheme.primary else signals.attention
        )
        findings.forEach { f ->
          Column {
            Text("“${f.quote}”", style = MaterialTheme.typography.titleMedium)
            Text(f.why, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
      Text(advice, style = MaterialTheme.typography.titleLarge)
      if (!confirmed) Column {
        Button(onClick = onConfirm, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) { Text(confirmLabel, style = MaterialTheme.typography.titleMedium) }
        TextButton(onClick = onReject, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(if (isBangla) "এটা ঠিক নয়" else "This isn’t right") }
      }
    }
  }
}

// ── Crash detection, missed check-in, distress phrase ──────────────────────────────────

/**
 * One question for every automatic trigger. [remaining] runs from 1 to 0 and the line
 * shortens with it. What happens at zero is the feature's decision; [atZero] must state it plainly.
 */
@Composable
fun AreYouOkLayout(reason: String, atZero: String, seconds: Int, remaining: Float, isBangla: Boolean, modifier: Modifier = Modifier, okTag: String = "btn_are_ok", helpTag: String = "btn_are_help", helpLabel: String = if (isBangla) "সাহায্য চাই" else "Get help", onOk: () -> Unit = {}, onHelp: () -> Unit = {}) {
  // Its own sky, because it is also shown in a dialog above other screens.
  Sky(modifier, remember { SkyState(Mood.Ask) }) {
    Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
      Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(reason, style = MaterialTheme.typography.titleLarge, color = Ramisa.signals.ink2, modifier = Modifier.padding(top = 12.dp))
        Text(if (isBangla) "আপনি ঠিক আছেন?" else "Are you OK?", style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { heading() })
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(seconds.digits(isBangla), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(18.dp))
          Text(atZero, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
        StatusLine(LinkState.Sent, width = 10.dp, progress = remaining)
        Button(onClick = onOk, shape = MaterialTheme.shapes.extraLarge, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Mood.Ask.ink), modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 112.dp).testTag(okTag)) {
          Text(if (isBangla) "আমি ঠিক আছি" else "I’m OK", style = MaterialTheme.typography.displaySmall)
        }
        Button(onClick = onHelp, shape = MaterialTheme.shapes.extraLarge, colors = ButtonDefaults.buttonColors(containerColor = Alarm, contentColor = Color.White), modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp).testTag(helpTag)) {
          Text(helpLabel, style = MaterialTheme.typography.displaySmall)
        }
      }
    }
  }
}
