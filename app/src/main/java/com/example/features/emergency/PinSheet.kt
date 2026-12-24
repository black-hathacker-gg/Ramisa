package com.example.features.emergency

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Ramisa

private const val MAX_PIN = 8

/**
 * Closing an alert needs the safety PIN, so a person forced to "cancel it" can't do so without it.
 * The keypad is drawn in-app rather than using the system keyboard:
 *  - keys are 64 dp+ instead of ~40 dp, and always in the same place;
 *  - no keyboard slide-in covering the screen, no autocorrect or suggestion strip learning the PIN;
 *  - the dots shake on a wrong PIN, so the error is felt and seen without reading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinSheet(
  pin: String,
  error: String?,
  isBangla: Boolean,
  onPin: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  hasPin: Boolean = true
) {
  val signals = Ramisa.signals
  val haptics = LocalHapticFeedback.current
  val shake = remember { androidx.compose.animation.core.Animatable(0f) }
  LaunchedEffect(error) {
    if (error != null) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) shake.animateTo(x, spring(stiffness = 4_000f))
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(if (isBangla) "আপনি কি নিরাপদ?" else "Are you safe?", style = MaterialTheme.typography.headlineSmall)
      Text(
        when {
          !hasPin && isBangla -> "আপনি এখনো নিরাপত্তা PIN সেট করেননি। সতর্কতা বন্ধ করতে নিচে নিশ্চিত করুন।"
          !hasPin -> "You haven’t set a safety PIN yet. Confirm below to close this alert."
          isBangla -> "সতর্কতা বন্ধ করতে নিরাপত্তা PIN দিন"
          else -> "Enter your safety PIN to close the alert"
        },
        style = MaterialTheme.typography.bodyMedium, color = signals.ink2, textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp)
      )

      if (hasPin) {
        // Dots
        Row(
          Modifier.padding(vertical = 24.dp).heightIn(min = 24.dp)
            .graphicsLayer { translationX = shake.value * density }
            .semantics { contentDescription = if (isBangla) "${pin.length} সংখ্যা দেওয়া হয়েছে" else "${pin.length} digits entered" }
            .testTag("input_resolve_pin"),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          val slots = maxOf(4, pin.length)
          repeat(slots) { i ->
            val filled = i < pin.length
            val scale by animateFloatAsState(if (filled) 1f else 0.6f, spring(dampingRatio = 0.5f), label = "dot")
            val color = if (error != null) signals.alarmInk else MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.size(14.dp)) {
              if (filled) drawCircle(color, radius = size.minDimension / 2 * scale)
              else drawCircle(color.copy(alpha = 0.25f), radius = size.minDimension / 2 * scale)
            }
          }
        }
        error?.let {
          Text(
            it, color = signals.alarmInk, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive }
          )
        }

        // Keypad
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              row.forEach { key ->
                Box(Modifier.weight(1f).aspectRatio(1.6f)) {
                  when (key) {
                    "" -> Unit
                    "⌫" -> Key(onClick = { if (pin.isNotEmpty()) onPin(pin.dropLast(1)) }, label = if (isBangla) "মুছুন" else "Delete") {
                      Icon(Icons.AutoMirrored.Outlined.Backspace, null)
                    }
                    else -> Key(onClick = {
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      if (pin.length < MAX_PIN) onPin(pin + key)
                    }, label = key) {
                      Text(key, style = MaterialTheme.typography.headlineSmall)
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        Text(
          if (isBangla) "ভবিষ্যতের সতর্কতা সুরক্ষিত রাখতে সেটিংসে গিয়ে ৪ সংখ্যার PIN সেট করতে পারেন।"
          else "You can set a 4-digit safety PIN in Settings to protect future alerts.",
          style = MaterialTheme.typography.bodySmall, color = signals.ink2, textAlign = TextAlign.Center,
          modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).testTag("resolve_no_pin_notice")
        )
      }

      Button(
        onClick = onConfirm,
        enabled = !hasPin || pin.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 20.dp).testTag("dialog_btn_confirm_resolve")
      ) { Text(if (isBangla) "নিশ্চিত করুন" else "Confirm I'm safe", style = MaterialTheme.typography.titleSmall) }
    }
  }
}

@Composable
private fun Key(onClick: () -> Unit, label: String, content: @Composable () -> Unit) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = Modifier.fillMaxSize().semantics { contentDescription = label }
  ) { Box(contentAlignment = Alignment.Center) { content() } }
}
