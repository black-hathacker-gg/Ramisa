package com.example.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMood

data class DockItem(val key: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/** The sun: the only round red thing in the app. [progress] closes a white ring around its edge. */
@Composable
fun SosSun(progress: Float, size: Dp, modifier: Modifier = Modifier, ring: Boolean = true, content: @Composable () -> Unit) {
  Box(
    modifier.size(size).scale(1f - 0.08f * (progress * 6f).coerceAtMost(1f)).shadow(12.dp, CircleShape, ambientColor = Color(0xFFA8002F), spotColor = Color(0xFFA8002F)).clip(CircleShape),
    contentAlignment = Alignment.Center
  ) {
    Canvas(Modifier.matchParentSize()) {
      val w = this.size.width
      drawCircle(Brush.radialGradient(0f to Color(0xFFFF8F8F), 0.38f to Color(0xFFE8193A), 0.78f to Color(0xFFB8002F), 1f to Color(0xFF8E0030), center = Offset(w * 0.34f, w * 0.24f), radius = w * 0.86f))
      if (ring && progress > 0f) {
        val s = w * 0.07f
        drawArc(Color.White, -90f, 360f * progress, false, Offset(s, s), Size(w - 2 * s, w - 2 * s), style = Stroke(s, cap = StrokeCap.Round))
      }
    }
    CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
  }
}

/** A wide version for sending again, where the round button would not fit. */
@Composable
fun SosBar(progress: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val card = LocalMood.current.card
  Box(modifier.clip(MaterialTheme.shapes.large).background(card), contentAlignment = Alignment.Center) {
    Canvas(Modifier.matchParentSize()) { drawRect(Color.White.copy(alpha = 0.3f), size = Size(size.width * progress, size.height)) }
    content()
  }
}

/** The places, floating, with SOS beside them. Tap SOS to open it, hold to send. Home shows its own, larger SOS. */
@Composable
fun SosDock(
  items: List<DockItem>,
  selectedKey: String?,
  onSelect: (DockItem) -> Unit,
  onSosTap: () -> Unit,
  onSosHold: () -> Unit,
  sosLabel: String,
  sosHoldLabel: String,
  modifier: Modifier = Modifier,
  showSos: Boolean = true
) {
  // The dock can't grow with the text, so its labels stop at 1.15x. Everything else scales fully.
  val density = LocalDensity.current
  CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
    Row(
      modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
    ) {
      Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 6.dp) {
        Row(Modifier.padding(6.dp)) { items.forEach { DockButton(it, it.key == selectedKey, onSelect) } }
      }
      if (showSos) HoldToSend(onComplete = onSosHold, onTap = onSosTap, tapLabel = sosLabel, holdLabel = sosHoldLabel, modifier = Modifier.testTag("sos_button")) { progress ->
        SosSun(progress, 68.dp) { Text("SOS", style = MaterialTheme.typography.titleLarge) }
      }
    }
  }
}

@Composable
private fun DockButton(item: DockItem, selected: Boolean, onSelect: (DockItem) -> Unit) {
  val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
  Row(
    Modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
      .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item) })
      .testTag("dock_${item.key}").semantics { contentDescription = item.label }
      .heightIn(min = 54.dp).widthIn(min = 54.dp).padding(horizontal = if (selected) 18.dp else 13.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(if (selected) item.selectedIcon else item.icon, null, tint = ink, modifier = Modifier.size(24.dp))
    if (selected) Text(item.label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
  }
}
