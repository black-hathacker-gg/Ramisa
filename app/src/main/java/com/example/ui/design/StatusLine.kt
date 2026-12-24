package com.example.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Ramisa

/**
 * The same language as the planets, as a line: dots are off, dashes are waiting or unconfirmed,
 * solid is confirmed, and a solid line that ends in a dot is delivered. [progress] shortens the
 * confirmed part and leaves dots behind.
 */
@Composable
fun StatusLine(state: LinkState, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, width: Dp = 5.dp, progress: Float = 1f) {
  Canvas(modifier.fillMaxWidth().height(width * 2.4f)) {
    val w = width.toPx(); val y = size.height / 2
    val end = size.width - w
    val split = w + (end - w) * if (state == LinkState.Off) 0f else progress.coerceIn(0f, 1f)
    val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, w * 2f))
    if (split < end) drawLine(color, Offset(split, y), Offset(end, y), w * 0.6f, StrokeCap.Round, dots, alpha = 0.45f)
    if (split > w) drawLine(color, Offset(w, y), Offset(split, y), w, StrokeCap.Round, if (state == LinkState.Waiting) PathEffect.dashPathEffect(floatArrayOf(w * 2, w * 2)) else null)
    if (state == LinkState.Delivered && progress >= 1f) drawCircle(color, w * 1.15f, Offset(end, y))
  }
}

/** A dashed edge marks anything AI wrote until a person confirms it; then the edge turns solid. */
fun Modifier.draftEdge(confirmed: Boolean, color: Color, corner: Dp = 28.dp): Modifier = drawBehind {
  val w = 2.5.dp.toPx()
  drawRoundRect(color, Offset(w / 2, w / 2), size.copy(size.width - w, size.height - w), CornerRadius(corner.toPx()),
    Stroke(w, cap = StrokeCap.Round, pathEffect = if (confirmed) null else PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 3))))
}

@Composable
fun SoftDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, color = Ramisa.signals.hairline)
