package com.example.ui.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Ramisa

/**
 * The RAMISA mark, redrawn as geometry instead of the raster logo: the same pin-over-ripples idea,
 * reduced to two strokes and a dot so it survives 20 dp, dark mode and monochrome.
 */
@Composable
fun RamisaMark(modifier: Modifier = Modifier, size: Dp = 28.dp, ink: Color = MaterialTheme.colorScheme.onBackground, accent: Color = Ramisa.signals.alarm) {
  Canvas(modifier.size(size)) {
    val w = this.size.width
    val stroke = w * 0.085f
    // Pin: a circle that tapers into a point.
    val cx = w / 2f
    val r = w * 0.25f
    val cy = w * 0.36f
    val tipY = w * 0.80f
    val pin = Path().apply {
      moveTo(cx, tipY)
      cubicTo(cx - r * 0.55f, tipY - w * 0.17f, cx - r, cy + r * 0.55f, cx - r, cy)
      arcTo(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), 180f, 180f, false)
      cubicTo(cx + r, cy + r * 0.55f, cx + r * 0.55f, tipY - w * 0.17f, cx, tipY)
      close()
    }
    drawPath(pin, ink, style = Stroke(stroke))
    drawCircle(accent, radius = r * 0.36f, center = Offset(cx, cy))
    // One ripple under the tip.
    drawArc(
      ink.copy(alpha = 0.45f), startAngle = 20f, sweepAngle = 140f, useCenter = false,
      topLeft = Offset(w * 0.14f, tipY - w * 0.08f), size = Size(w * 0.72f, w * 0.20f),
      style = Stroke(stroke * 0.8f)
    )
  }
}

/** Heading above a group. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
  Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      text,
      style = MaterialTheme.typography.titleLarge,
      modifier = Modifier.weight(1f).semantics { heading() }
    )
    trailing?.invoke(this)
  }
}

/**
 * Quick exit. Domestic-violence support websites put a "leave this site" button on every page
 * because the person being protected is often being watched. RAMISA's equivalent swaps the app
 * for its calculator disguise in one tap, from any calm screen.
 */
@Composable
fun QuickExitButton(onExit: () -> Unit, modifier: Modifier = Modifier, label: String = "Quick exit") {
  IconButton(onClick = onExit, modifier = modifier.testTag("btn_quick_exit")) {
    Icon(Icons.Outlined.VisibilityOff, contentDescription = label, modifier = Modifier.size(22.dp))
  }
}

/** A flat top bar: no fill, no shadow; the page owns its colour. */
@Composable
fun RamisaTopBar(
  title: String? = null,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  backLabel: String = "Back",
  actions: @Composable RowScope.() -> Unit = {}
) {
  Row(
    modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (onBack != null) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel) }
    } else {
      Spacer(Modifier.width(16.dp))
    }
    if (title != null) {
      Text(
        title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).semantics { heading() }
      )
    } else Spacer(Modifier.weight(1f))
    actions()
  }
}

enum class Tone { Neutral, Safe, Attention, Alarm }

@Composable
fun toneColor(tone: Tone): Pair<Color, Color> {
  val s = Ramisa.signals
  return when (tone) {
    Tone.Neutral -> MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.surfaceVariant
    Tone.Safe -> s.safe to s.safeWash
    Tone.Attention -> s.attention to s.attentionWash
    Tone.Alarm -> s.alarmInk to s.alarmWash
  }
}

/** A compact status token: a dot plus at most three words. */
@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
  val (fg, bg) = toneColor(tone)
  Surface(
    onClick = onClick ?: {},
    enabled = onClick != null,
    shape = CircleShape,
    color = bg,
    contentColor = fg,
    modifier = modifier.heightIn(min = 32.dp)
  ) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
      if (icon != null) Icon(icon, null, Modifier.size(16.dp)) else Box(Modifier.size(6.dp).padding(0.dp)) {
        Canvas(Modifier.size(6.dp)) { drawCircle(fg) }
      }
      Spacer(Modifier.width(8.dp))
      Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
  }
}

/** Square icon well used by rows and tiles. */
@Composable
fun IconWell(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface, well: Color = MaterialTheme.colorScheme.surfaceVariant, size: Dp = 40.dp) {
  Surface(modifier.size(size), shape = MaterialTheme.shapes.small, color = well, contentColor = tint) {
    Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(size * 0.5f)) }
  }
}

/** Hairline-bordered container. Separation by line, not shadow, keeps the page flat and quiet. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) {
  val border = BorderStroke(1.dp, Ramisa.signals.hairline)
  if (onClick != null) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = color, border = border) { Column(content = content) }
  } else {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = color, border = border) { Column(content = content) }
  }
}

/** One line of navigation: icon, title, optional quiet trailing text, chevron. */
@Composable
fun NavRow(
  title: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  trailing: String? = null,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  showChevron: Boolean = true,
  padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
) {
  Row(
    modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(padding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    IconWell(icon, tint = tint)
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = Ramisa.signals.ink2, maxLines = 1)
    if (showChevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Ramisa.signals.ink3, modifier = Modifier.size(20.dp))
  }
}

/**
 * Progressive disclosure: the one rule behind "less text on screen". Every explanation that is
 * true but not needed to act lives behind a single quiet line and opens in place.
 */
@Composable
fun Disclosure(
  title: String,
  modifier: Modifier = Modifier,
  initiallyOpen: Boolean = false,
  testTag: String? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  var open by rememberSaveable { mutableStateOf(initiallyOpen) }
  val turn by animateFloatAsState(if (open) 180f else 0f, tween(Ramisa.motion.standard), label = "chevron")
  Column(modifier.fillMaxWidth()) {
    Row(
      Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = Role.Button, onClickLabel = title) { open = !open }
        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(title, style = MaterialTheme.typography.labelLarge, color = Ramisa.signals.ink2, modifier = Modifier.weight(1f))
      Icon(Icons.Filled.KeyboardArrowDown, null, tint = Ramisa.signals.ink2, modifier = Modifier.size(20.dp).rotate(turn))
    }
    AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
      Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
  }
}

/** Vertical breathing room in grid units, so spacing is always deliberate. */
@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))
