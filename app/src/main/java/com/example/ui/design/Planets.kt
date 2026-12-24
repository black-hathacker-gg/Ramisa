package com.example.ui.design

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Gold
import com.example.ui.theme.LocalMood
import com.example.ui.theme.Ramisa
import androidx.compose.material3.MaterialTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * How far a message has really got. Never show a state the data can't prove: [Sent] needs a network
 * receipt and [Delivered] needs a delivery receipt.
 *
 *  [Off]        dotted outline            nobody there, switched off, or not confirmed
 *  [Waiting]    outline that pulses       on its way, no receipt yet
 *  [Sent]       lit planet                confirmed sent (or, before an alert, ready to receive one)
 *  [Delivered]  gold planet               confirmed delivered
 */
enum class LinkState { Off, Waiting, Sent, Delivered }

/** One trusted person. [kind] fixes their planet and colour; use their place in the full list. */
data class Orbiter(val id: String, val name: String, val kind: Int, val link: LinkState = LinkState.Sent, val failed: Boolean = false)

/** What sits in the middle of the orbits. */
enum class Core { You, Sos, Eclipse }

val PlanetColors = listOf(Color(0xFFFF2F8A), Color(0xFFFFB01F), Color(0xFF7D4DFF), Color(0xFF00B2C6), Color(0xFFFF6A3A))
private val Shade = Color(0xFF340042)
private const val TAU = (2 * PI).toFloat()
private const val TOP = (-PI / 2).toFloat()
private const val LEAN = -21.8f

private fun wrapAngle(a: Float): Float = ((a + PI.toFloat()) % TAU + TAU) % TAU - PI.toFloat()
private fun mixf(a: Float, b: Float, t: Float) = a + (b - a) * t

private class Body(var angle: Float, link: LinkState) {
  var link = link
  var lit = if (link == LinkState.Sent || link == LinkState.Delivered) 1f else 0f
  var gold = if (link == LinkState.Delivered) 1f else 0f
  var tail = -1f
  var radius = -1f
  var spin = angle
  var pop = 0f
}

/** The moving part. Plain fields, stepped once a frame; [tick] is the only thing Compose watches. */
private class Orbits {
  val bodies = LinkedHashMap<String, Body>()
  var spin = 0f; var boost = 0f
  var roll = 0f; var pitch = 0f; var vRoll = 0f; var vPitch = 0f
  var heldFor = -1f
  var time = 0f
  var speed = 0f
  var tick by mutableLongStateOf(0L)
  var hits: List<Pair<Offset, Int>> = emptyList()

  fun body(p: Orbiter, i: Int) = bodies.getOrPut(p.id) { Body(-0.5f + i * 2.35f, p.link) }

  fun step(dt: Float, people: List<Orbiter>, hold: Float, alert: Boolean, aligned: Boolean) {
    time += dt
    vRoll += (-roll * 14f - vRoll * 3f) * dt; vPitch += (-pitch * 14f - vPitch * 3f) * dt
    roll = (roll + vRoll * dt).coerceIn(-0.5f, 0.5f); pitch = (pitch + vPitch * dt).coerceIn(-0.5f, 0.5f)
    spin = (spin * exp(-dt * 0.65f)).coerceIn(-9f, 9f)
    if (heldFor >= 0f) heldFor += dt
    boost = (boost + if (heldFor > 0.22f) dt * 0.75f else -dt * 0.55f).coerceIn(0f, 1f)
    val push = (if (spin < -0.3f) -1f else 1f) * boost * boost * 8f
    speed = min(10f, abs(spin) + abs(push))
    val list = people.mapIndexed { i, p -> body(p, i) }
    bodies.keys.retainAll(people.map { it.id }.toSet())
    // Keep planets apart, so one never hides another's name.
    if (!aligned && hold == 0f && speed < 1.2f) {
      val keep = min(1.15f, 4.8f / list.size.coerceAtLeast(1))
      for (i in list.indices) for (j in 0 until i) {
        val d = wrapAngle(list[i].angle - list[j].angle)
        val gap = keep - abs(d)
        if (gap > 0f) { val f = gap * (if (d < 0) -1f else 1f) * dt * 2.4f; list[i].angle += f; list[j].angle -= f }
      }
    }
    list.forEachIndexed { i, b ->
      val p = people[i]
      val on = p.link == LinkState.Sent || p.link == LinkState.Delivered
      if (b.link != p.link) { if (on) b.pop = 1f; b.link = p.link }
      b.pop = max(0f, b.pop - dt * 1.3f)
      b.lit += ((if (on) 1f else 0f) - b.lit) * (1 - exp(-dt * 7f))
      b.gold += ((if (p.link == LinkState.Delivered) 1f else 0f) - b.gold) * (1 - exp(-dt * 4f))
      b.tail += (tailFor(on, alert) - b.tail) * (1 - exp(-dt * 5f))
      b.radius += (radiusFor(i, list.size) - b.radius) * (1 - exp(-dt * 5f))
      b.spin += dt * (0.6f + speed * 1.1f)
      when {
        hold > 0.13f && on -> b.angle = tipAngle(hold, onIndex(people, i), people.count { it.link != LinkState.Off })
        hold > 0f -> Unit
        aligned -> b.angle += wrapAngle(-0.95f + i * 0.3f + sin(time * 0.8f) * 0.05f - b.angle) * (1 - exp(-dt * 2.2f))
        else -> b.angle += dt * ((if (p.link == LinkState.Off) 0.03f else 0.17f / (1 + i * 0.38f)) + (spin + push) / (1 + i * 0.3f))
      }
    }
    tick++
  }

  fun tailFor(on: Boolean, alert: Boolean) = if (!on) 0f else if (alert) 1f else min(0.5f, 0.24f + speed * 0.035f)
  fun radiusFor(i: Int, n: Int) = if (n < 2) 0.8f else 0.63f + 0.37f * i / (n - 1)
  fun onIndex(people: List<Orbiter>, i: Int) = people.take(i).count { it.link != LinkState.Off }

  /** Push along the orbits in the direction the finger moves around the centre. */
  fun stir(at: Offset, by: Offset, unit: Float, strength: Float) {
    val y = at.y * 1.38f
    spin += (at.x * by.y * 1.38f - y * by.x) / max(3600f * unit * unit, at.x * at.x + y * y) * strength
    vPitch -= by.y / unit * 0.02f; vRoll += by.x / unit * 0.006f
  }
}

private fun ringFill(hold: Float, index: Int, count: Int) = (hold * count - index).coerceIn(0f, 1f)
private fun tipAngle(hold: Float, index: Int, count: Int) = TOP + ringFill(hold, index, count) * TAU

/**
 * The people who will be alerted, as planets around whatever [core] holds.
 *
 * Swirl or flick to spin them; press and hold the orbits to make them race. Both are only for fun
 * and never send anything. While [hold] runs from 0 to 1 the orbits straighten into glass rings that
 * close one by one, so the person can see how much longer to keep holding.
 */
@Composable
fun PlanetSystem(
  people: List<Orbiter>,
  description: String,
  modifier: Modifier = Modifier,
  core: Core = Core.You,
  hold: Float = 0f,
  showNames: Boolean = core != Core.Eclipse,
  onTapPlanet: ((Orbiter) -> Unit)? = null,
  onAdd: (() -> Unit)? = null,
  openLabel: String? = null,
  center: @Composable BoxScope.() -> Unit = {}
) {
  val motion = Ramisa.motion.enabled
  val mood = LocalMood.current
  val orbits = remember { Orbits() }
  // With nobody added, three empty orbits show where people will go.
  val shown = people.ifEmpty { List(3) { Orbiter("empty$it", "+", it, LinkState.Off) } }
  val alert = core == Core.Eclipse
  val aligned = alert && people.isNotEmpty() && people.all { it.link == LinkState.Delivered }
  val now by rememberUpdatedState(shown)
  val holdNow by rememberUpdatedState(hold)
  val alertNow by rememberUpdatedState(alert)
  val alignedNow by rememberUpdatedState(aligned)
  if (motion) LaunchedEffect(orbits) {
    var last = withInfiniteAnimationFrameNanos { it }
    while (true) withInfiniteAnimationFrameNanos { t ->
      orbits.step(((t - last) / 1e9f).coerceIn(0f, 0.05f), now, holdNow, alertNow, alignedNow)
      last = t
    }
  }
  val measurer = rememberTextMeasurer(12)
  val labelStyle = MaterialTheme.typography.labelMedium
  val labels = remember(shown, labelStyle, showNames) {
    if (!showNames) emptyList() else shown.map { p ->
      val first = p.name.trim().substringBefore(' ')
      measurer.measure(if (first.length > 10) first.take(9) + "…" else first, labelStyle)
    }
  }
  val tapPlanet by rememberUpdatedState(onTapPlanet)
  val add by rememberUpdatedState(onAdd)
  val touch = Modifier.pointerInput(motion) {
    awaitEachGesture {
      val down = awaitFirstDown()
      down.consume()
      val middle = Offset(size.width / 2f, size.height / 2f)
      val reach = 36.dp.toPx()
      val hit = orbits.hits.minByOrNull { (at, _) -> (at - down.position).getDistance() }?.takeIf { (at, _) -> (at - down.position).getDistance() < reach }?.second
      var moved = 0f
      if (motion) orbits.heldFor = 0f
      val started = down.uptimeMillis
      try {
        while (true) {
          val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
          if (!change.pressed) {
            change.consume()
            if (moved < 8.dp.toPx() && change.uptimeMillis - started < 300) hit?.let { i ->
              val p = now.getOrNull(i) ?: return@let
              if (p.id.startsWith("empty")) add?.invoke() else tapPlanet?.invoke(p)
            }
            break
          }
          val by = change.positionChange()
          if (by != Offset.Zero) {
            moved += by.getDistance()
            if (motion) orbits.stir(change.position - middle, by, density, 3.4f)
            change.consume()
          }
        }
      } finally { orbits.heldFor = -1f }
    }
  }
  Box(
    modifier.then(touch).semantics {
      contentDescription = description
      val open = onAdd.takeIf { people.isEmpty() } ?: onTapPlanet?.let { tap -> { people.firstOrNull()?.let(tap); Unit } }
      if (open != null && openLabel != null) onClick(openLabel) { open(); true }
    },
    contentAlignment = Alignment.Center
  ) {
    Canvas(Modifier.matchParentSize()) {
      orbits.tick
      scene(orbits, shown, labels, core, hold, aligned, motion, mood.ink, mood.accent, mood.onAccent, mood.bottom, front = false)
    }
    center()
    // Planets on the near side of their orbit pass in front. This layer takes no touches.
    Canvas(Modifier.matchParentSize().clearAndSetSemantics { }) {
      orbits.tick
      scene(orbits, shown, labels, core, hold, aligned, motion, mood.ink, mood.accent, mood.onAccent, mood.bottom, front = true)
    }
  }
}

private class Placed(val index: Int, val at: Offset, val depth: Float, val color: Color)

private fun DrawScope.scene(
  orbits: Orbits, people: List<Orbiter>, labels: List<TextLayoutResult>, core: Core, hold: Float, aligned: Boolean,
  moving: Boolean, ink: Color, accent: Color, onAccent: Color, ground: Color, front: Boolean
) {
  val u = density
  val n = people.size
  val alert = core == Core.Eclipse
  val t = orbits.time
  val full = min(size.width / 2 - 28 * u, size.height * 0.56f)
  if (full <= 0f) return
  val o = center
  // 0 = tilted orbits, 1 = rings seen face on
  val flat = (hold * 8f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
  val squash = cos(mixf((0.76f + orbits.pitch * 0.7f).coerceIn(0.66f, 1.15f), 0.04f, flat))
  val gap = if (n > 1) full * 0.37f / (n - 1) else 40 * u
  val pr = min(full * 0.108f, max(11 * u, gap * 0.6f))
  // Face on, the rings are as tall as they are wide, so draw them in enough to keep the planets inside.
  val drawIn = max(0.09f, 1f - (size.height / 2 - pr * 1.3f) / full)
  val lit = people.count { it.link != LinkState.Off }
  if (!front) {
    sparkles(t, moving)
    core(core, o, full, t, hold, aligned, moving, accent, onAccent, ground, people.any { it.link == LinkState.Waiting }, squash)
  }
  val placed = people.mapIndexed { i, p ->
    val b = orbits.body(p, i)
    if (b.radius < 0f || !moving) b.radius = orbits.radiusFor(i, n)
    val on = p.link == LinkState.Sent || p.link == LinkState.Delivered
    if (b.tail < 0f || !moving) b.tail = orbits.tailFor(on, alert)
    if (!moving) { b.lit = if (on) 1f else 0f; b.gold = if (p.link == LinkState.Delivered) 1f else 0f }
    val r = full * b.radius * (1 - flat * drawIn)
    val roll = (-0.2f + (orbits.roll * 0.7f).coerceIn(-0.12f, 0.35f) + (i - 1) * 0.05f) * (1 - flat)
    val cr = cos(roll); val sr = sin(roll)
    fun at(a: Float): Offset { val x = r * cos(a); val y = r * sin(a) * squash; return Offset(o.x + x * cr - y * sr, o.y + x * sr + y * cr) }
    var color = lerp(PlanetColors[p.kind.mod(PlanetColors.size)], Gold, b.gold)
    if (alert || hold > 0f) color = lerp(color, Color.White, 0.14f * (1 - b.gold))
    val fill = if (on) ringFill(hold, orbits.onIndex(people, i), lit) else 0f
    val angle = if (on && flat > 0f) b.angle + wrapAngle(TOP + fill * TAU - b.angle) * flat else b.angle
    if (!front) {
      val soft = if (on) 1 - flat else 1f
      if (b.lit < 0.5f) repeat(44) { j -> drawCircle(ink, (if (p.failed) 2.3f else 1.7f) * u, at(j / 44f * TAU), alpha = if (p.failed) 0.75f else 0.4f) }
      else if (soft > 0f) {
        val path = Path().apply { for (j in 0..60) { val q = at(j / 60f * TAU); if (j == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) } }
        drawPath(path, lerp(color, Color.White, 0.55f), alpha = 0.6f * soft, style = Stroke(1.6f * u))
        tail(::at, angle, b.tail, color, pr, o, b.lit * soft)
      }
      if (on && flat > 0f) glassRing(::at, fill, color, min(full * 0.085f, min(gap * 0.5f, 15 * u)), flat, ink)
    }
    Placed(i, at(angle), sin(angle), color)
  }
  if (!front) orbits.hits = placed.map { it.at to it.index }
  placed.filter { (it.depth > 0) == front }.sortedBy { it.depth }.forEach { s ->
    val p = people[s.index]; val b = orbits.body(p, s.index)
    val r = pr * (1 + s.depth * 0.14f * (1 - flat)) * (1 + b.pop * 0.35f)
    if (p.link == LinkState.Waiting && moving) repeat(4) { j ->
      val f = (t * 0.8f + j / 4f + s.index * 0.2f) % 1f
      drawCircle(Color.White, 2.6f * u, o + (s.at - o) * (0.32f + f * 0.6f), alpha = sin(f * PI.toFloat()).coerceIn(0f, 1f))
    }
    if (b.lit < 0.98f) {
      if (p.link == LinkState.Waiting) drawCircle(ink, r, s.at, alpha = if (moving) 0.3f + 0.15f * sin(t * 5 + s.index) else 0.35f)
      ghost(s.at, r, ink, 1 - b.lit)
    }
    if (b.lit > 0.02f) {
      val d = (o - s.at); val m = d.getDistance().coerceAtLeast(1f)
      planet(s.at, r, p.kind, s.color, if (moving) b.spin else 1f, Offset(d.x / m * 0.6f - 0.35f, d.y / m * 0.6f - 0.5f), b.gold, b.lit)
    }
    if (b.pop > 0f) drawCircle(lerp(s.color, Color.White, 0.5f), r * (1 + (1 - b.pop) * 2.2f), s.at, alpha = b.pop, style = Stroke((3 * b.pop + 0.5f) * u))
    labels.getOrNull(s.index)?.let { label ->
      val a = (1 - hold * 20f).coerceIn(0f, 1f) * ((4f - orbits.speed) / 1.5f).coerceIn(0f, 1f)
      if (a <= 0f) return@let
      val w = label.size.width; val h = label.size.height
      val x = (s.at.x - w / 2f).coerceIn(4 * u, max(4 * u, size.width - w - 4 * u))
      val y = if (p.id.startsWith("empty")) s.at.y - h / 2f
        else if (s.at.y < o.y - 10 * u) s.at.y - r - 2 * u - h - (if (p.kind.mod(5) == 1) 2 * u else 0f) else s.at.y + r + 2 * u + (if (p.kind.mod(5) == 1) 2 * u else 0f)
      drawText(label, ink, Offset(x, y.coerceIn(0f, max(0f, size.height - h))), alpha = a)
    }
  }
}

/** The glow in the middle: SOS sits on it at rest, and it becomes an eclipse during an alert. */
private fun DrawScope.core(core: Core, o: Offset, full: Float, t: Float, hold: Float, aligned: Boolean, moving: Boolean, accent: Color, onAccent: Color, ground: Color, waiting: Boolean, squash: Float) {
  fun halo(c: Color, from: Float, to: Float, alpha: Float) = drawCircle(Brush.radialGradient(from / to to c.copy(alpha = alpha), 1f to c.copy(alpha = 0f), center = o, radius = to), to, o)
  if (core == Core.Eclipse) {
    val r = full * 0.29f
    val c = if (aligned) Gold else Color(0xFFFF7896)
    val pulse = if (moving) 0.5f + 0.5f * sin(t * 2.4f) else 0.5f
    val out = r * (1.75f + pulse * 0.2f)
    drawCircle(Brush.radialGradient(0.5f to lerp(c, Color.White, 0.55f), 0.65f to c.copy(alpha = 0.6f), 1f to c.copy(alpha = 0f), center = o, radius = out), out, o)
    drawCircle(lerp(ground, Color(0xFF140014), 0.35f), r, o)
    if (moving && waiting) repeat(3) { i ->
      val f = (t * 0.45f + i / 3f) % 1f
      val w = r + f * (full - r); val h = w * mixf(1f, squash, f)
      drawOval(Color.White, Offset(o.x - w, o.y - h), Size(w * 2, h * 2), alpha = 0.4f * (1 - f), style = Stroke(2 * density))
    }
    return
  }
  val sos = core == Core.Sos
  val r = full * if (sos) 0.4f else 0.25f
  val c = if (sos) Color(0xFFFF466E) else accent
  halo(lerp(c, Color.White, 0.35f), r * 0.5f, r * (1.85f + (if (moving) sin(t * 1.6f) * 0.05f else 0f) + hold * 0.5f), (0.6f + hold * 0.3f).coerceAtMost(1f))
  if (sos) return
  drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.75f), lerp(c, Color.White, 0.2f), c), o - Offset(r * 0.35f, r * 0.45f), r * 1.5f), r, o)
  heart(o + Offset(0f, r * 0.04f), r * (0.42f + if (moving) 0.03f * sin(t * 3.2f) else 0f), onAccent)
}

private fun DrawScope.tail(at: (Float) -> Offset, head: Float, length: Float, color: Color, pr: Float, o: Offset, alpha: Float) {
  if (length < 0.02f || alpha <= 0f) return
  val n = ceil(80 * length).toInt() + 2
  val full = ((length - 0.5f) * 2).coerceIn(0f, 1f)
  val span = length * TAU
  val left = ArrayList<Offset>(n + 1); val right = ArrayList<Offset>(n + 1)
  for (j in 0..n) {
    val f = j / n.toFloat()
    val q = at(head - f * span); val d = at(head - f * span - 0.01f) - q
    val m = d.getDistance().coerceAtLeast(0.0001f)
    val h = pr * (0.3f * (1 - f) * (1 - full) + 0.15f * full) + 0.3f * density
    left += Offset(q.x - d.y / m * h, q.y + d.x / m * h); right += Offset(q.x + d.y / m * h, q.y - d.x / m * h)
  }
  val path = Path().apply {
    left.forEachIndexed { j, q -> if (j == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }
    right.asReversed().forEach { lineTo(it.x, it.y) }
    close()
  }
  val c = lerp(color, Color.White, 0.1f + 0.25f * full)
  if (length > 0.97f) { drawPath(path, c, alpha = alpha); return }
  // Fades from the planet back to nothing, following the orbit.
  val from = at(head - span) - o; val to = at(head) - o
  val a0 = atan2(from.y, from.x)
  val arc = ((atan2(to.y, to.x) - a0) % TAU + TAU) % TAU
  val sweep = SweepGradient(o.x, o.y, intArrayOf(c.copy(alpha = full).toArgb(), c.toArgb(), c.toArgb(), c.copy(alpha = full).toArgb()), floatArrayOf(0f, (arc / TAU).coerceIn(0.01f, 0.9f), ((arc + 0.2f) / TAU).coerceIn(0.02f, 0.95f), 1f))
  sweep.setLocalMatrix(Matrix().apply { setRotate(Math.toDegrees(a0.toDouble() - 0.02).toFloat(), o.x, o.y) })
  drawPath(path, ShaderBrush(sweep), alpha = alpha)
}

/** A glossy glass ring drawn clockwise from the top. What is still missing stays dotted. */
private fun DrawScope.glassRing(at: (Float) -> Offset, fill: Float, color: Color, w: Float, alpha: Float, ink: Color) {
  val n = 84
  val done = (n * fill).roundToInt()
  for (j in done until n step 3) drawCircle(ink, 1.9f * density, at(TOP + j / n.toFloat() * TAU), alpha = 0.4f * alpha)
  for (j in 0 until done) {
    val a = TOP + j / n.toFloat() * TAU
    val p = at(a); val q = at(TOP + min(done.toFloat(), j + 1.35f) / n * TAU)
    val s = (cos(a + 2.25f) + 1) / 2
    val shine = (max(0f, cos(a + 2.25f)).pow(9) + 0.7f * max(0f, cos(a - 0.9f)).pow(14)).coerceIn(0f, 1f)
    fun stroke(c: Color, width: Float, shift: Float = 0f, al: Float = 1f) = drawLine(c, p + Offset(shift, shift), q + Offset(shift, shift), width, alpha = al * alpha)
    stroke(lerp(color, Color(0xFF28001E), 0.42f - s * 0.16f), w)
    stroke(lerp(lerp(color, Color(0xFF3C0028), 0.2f), lerp(color, Color.White, 0.34f), (s * 0.75f + 0.12f).coerceIn(0f, 1f)), w * 0.74f)
    stroke(lerp(color, Color.White, 0.3f + s * 0.35f), w * 0.3f, -w * 0.13f)
    if (shine > 0.06f) stroke(Color.White, w * 0.2f, -w * 0.18f, shine)
    if (j % 7 == 0) drawCircle(Color(0xFFFFECB2), w * 0.14f, (p + q) / 2f, alpha = 0.85f * alpha)
  }
}

private fun DrawScope.ghost(at: Offset, r: Float, ink: Color, alpha: Float) {
  drawCircle(ink, r, at, alpha = 0.12f * alpha)
  val dash = PathEffect.dashPathEffect(floatArrayOf(3 * density, 5 * density))
  drawCircle(ink, r, at, alpha = 0.8f * alpha, style = Stroke(2.4f * density, cap = StrokeCap.Round, pathEffect = dash))
}

/** [kind]: 0 striped, 1 ringed, 2 cratered with a moon, 3 cloudy, 4 hearts. */
private fun DrawScope.planet(at: Offset, r: Float, kind: Int, color: Color, spin: Float, light: Offset, gold: Float, alpha: Float) {
  val k = kind.mod(5)
  val hi = lerp(color, Color.White, 0.5f); val lo = lerp(color, Shade, 0.3f)
  val out = r * (1.7f + gold * 0.7f)
  drawCircle(Brush.radialGradient(0.8f * r / out to lerp(color, Color.White, 0.3f).copy(alpha = 0.45f + gold * 0.3f), 1f to color.copy(alpha = 0f), center = at, radius = out), out, at, alpha = alpha)
  fun rings(start: Float) = rotate(LEAN, at) {
    listOf(Triple(1.72f, 0.2f, 0.95f), Triple(1.42f, 0.13f, 0.6f)).forEach { (q, w, a) ->
      drawArc(lerp(color, Color.White, if (q > 1.6f) 0.62f else 0.3f), start, 180f, false, Offset(at.x - r * q, at.y - r * q * 0.3f), Size(r * q * 2, r * q * 0.6f), alpha = a * alpha, style = Stroke(r * w))
    }
  }
  val mx = cos(spin * 1.6f) * r * 1.62f; val mz = sin(spin * 1.6f)
  fun moon() = drawCircle(lerp(color, Color.White, 0.78f), r * 0.21f, Offset(at.x + mx, at.y + mz * r * 0.42f - mx * 0.25f), alpha = alpha)
  if (k == 1) rings(180f)
  if (k == 2 && mz < 0) moon()
  drawCircle(color, r, at, alpha = alpha)
  val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, r)) }
  clipPath(disc) {
    rotate(LEAN, at) {
      translate(at.x, at.y) {
        fun drift(i: Int, n: Int) = (((i * 4f / n + spin * 0.55f) % 4f + 4f) % 4f - 2f) * r
        when (k) {
          0, 1 -> {
            listOf(Triple(-0.62f, 0.2f, hi), Triple(-0.2f, 0.26f, lo), Triple(0.24f, 0.14f, hi), Triple(0.6f, 0.26f, lo)).forEachIndexed { i, (v, h, c) ->
              val band = Path()
              for (j in 0..11) {
                val s = -1.1f + j * 0.2f
                val y = (v + 0.16f * (1 - s * s) + if (k == 0) 0.05f * sin(s * 7 + spin * 2 + i) else 0f) * r
                if (j == 0) band.moveTo(s * r, y) else band.lineTo(s * r, y)
              }
              drawPath(band, c, alpha = (if (k == 0) 0.75f else 0.45f) * alpha, style = Stroke(h * r))
            }
            if (k == 0) drawOval(hi, Offset(drift(0, 1) - 0.24f * r, 0.22f * r), Size(0.48f * r, 0.28f * r), alpha = 0.95f * alpha)
          }
          2 -> listOf(-0.4f to 0.24f, 0.3f to 0.32f, -0.05f to 0.17f, 0.55f to 0.2f, -0.55f to 0.15f, 0.1f to 0.26f).forEachIndexed { i, (v, s) ->
            val x = drift(i, 6)
            drawCircle(lo, s * r, Offset(x, v * r), alpha = 0.75f * alpha)
            drawCircle(hi, s * r * 0.72f, Offset(x + s * r * 0.22f, v * r + s * r * 0.25f), alpha = 0.4f * alpha)
          }
          3 -> listOf(-0.45f to 0.55f, 0.05f to 0.7f, 0.5f to 0.5f, -0.15f to 0.45f).forEachIndexed { i, (v, s) ->
            val x = drift(i, 4)
            listOf(Triple(0f, 0f, 1f), Triple(-0.5f, 0.07f, 0.7f), Triple(0.55f, 0.05f, 0.75f)).forEach { (a, b, q) ->
              val w = s * q * r * 0.6f; val h = s * q * r * 0.24f
              drawOval(lerp(color, Color.White, 0.72f), Offset(x + a * s * r - w, (v + b) * r - h), Size(w * 2, h * 2), alpha = 0.85f * alpha)
            }
          }
          else -> listOf(-0.35f to 0.24f, 0.35f to 0.32f, -0.1f to 0.2f, 0.6f to 0.2f, -0.6f to 0.18f).forEachIndexed { i, (v, s) ->
            heart(Offset(drift(i, 5), v * r), s * r, if (i % 2 == 1) hi else lerp(color, Color.White, 0.75f), 0.9f * alpha)
          }
        }
      }
    }
    // Lit from the middle, like a real one.
    val from = at + light * (r * 0.42f)
    drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.42f), 0.38f to Color.White.copy(alpha = 0f), 0.62f to Shade.copy(alpha = 0.12f), 1f to Shade.copy(alpha = 0.6f), center = from, radius = r * 1.5f), r * 1.02f, at, alpha = alpha)
    rotate(-34f, at + Offset(-r * 0.36f, -r * 0.48f)) { drawOval(Color.White, at + Offset(-r * 0.6f, -r * 0.6f), Size(r * 0.48f, r * 0.24f), alpha = 0.8f * alpha) }
  }
  if (k == 1) rings(0f)
  if (k == 2 && mz >= 0) moon()
}

private fun DrawScope.heart(at: Offset, s: Float, color: Color, alpha: Float = 1f) {
  drawPath(Path().apply {
    moveTo(at.x, at.y + s * 0.9f)
    cubicTo(at.x - s * 1.5f, at.y - s * 0.1f, at.x - s * 0.8f, at.y - s * 1.1f, at.x, at.y - s * 0.35f)
    cubicTo(at.x + s * 0.8f, at.y - s * 1.1f, at.x + s * 1.5f, at.y - s * 0.1f, at.x, at.y + s * 0.9f)
    close()
  }, color, alpha = alpha)
}

private val stars = List(26) { i -> Triple(abs(sin(i * 91.7f) * 437.5f) % 1f, abs(sin(i * 47.3f) * 913.1f) % 1f, 2f + i * 7 % 5 * 0.95f) }

private fun DrawScope.sparkles(t: Float, moving: Boolean) = stars.forEachIndexed { i, (x, y, s) ->
  val c = Offset(x * size.width, y * size.height); val r = s * density
  drawPath(Path().apply {
    moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r); quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
  }, Color.White, alpha = if (moving) 0.3f + 0.6f * (0.5f + 0.5f * sin(t * 1.5f + i * 1.7f)) else 0.6f)
}

/** A still planet for lists and pickers. Always next to words that say the same thing. */
@Composable
fun PlanetIcon(kind: Int, modifier: Modifier = Modifier, size: Dp = 48.dp, link: LinkState = LinkState.Sent, color: Color = PlanetColors[kind.mod(PlanetColors.size)]) {
  val ink = LocalMood.current.ink
  Canvas(modifier.size(size).clearAndSetSemantics { }) {
    val r = this.size.minDimension * 0.275f
    when (link) {
      LinkState.Sent -> planet(center, r, kind, color, 1f, Offset(-0.6f, -0.8f), 0f, 1f)
      LinkState.Delivered -> planet(center, r, kind, Gold, 1f, Offset(-0.6f, -0.8f), 0f, 1f)
      LinkState.Waiting -> { drawCircle(ink, r, center, alpha = 0.3f); ghost(center, r, ink, 1f) }
      LinkState.Off -> ghost(center, r, ink, 1f)
    }
  }
}

/** First letters of up to two words. Bangla letters keep their vowel sign. */
internal fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { word ->
  val first = word.first()
  val mark = word.getOrNull(1)?.takeIf { it.category == CharCategory.NON_SPACING_MARK || it.category == CharCategory.COMBINING_SPACING_MARK }
  if (mark != null) "$first$mark" else first.uppercase()
}.ifEmpty { "?" }

/** ASCII digits to Bangla digits when the interface is in Bangla. */
fun Int.digits(isBangla: Boolean): String = toString().digits(isBangla)
fun String.digits(isBangla: Boolean): String = if (!isBangla) this else map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")
