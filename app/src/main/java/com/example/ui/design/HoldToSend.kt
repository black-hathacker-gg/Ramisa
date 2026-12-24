package com.example.ui.design

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.ui.theme.Ramisa
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Press-and-hold commitment.
 *
 * Why a hold instead of tap → dialog → tap:
 *  - A dialog demands reading plus a second, aimed tap on a small target. A hold needs neither:
 *    any part of a large target, one continuous gesture, no reading.
 *  - Accidental activations upset the user and the people who receive them. A hold of
 *    [com.example.ui.theme.Motion.holdToSendMillis] cannot come from a brush or a pocket.
 *  - Releasing early cancels, so the gesture is its own undo. No "are you sure?" needed.
 *  - Progress is also felt, not only seen: [ticks] haptic ticks then one strong confirmation, so
 *    it works with the phone held low, in a pocket or with eyes elsewhere.
 *
 * A short tap is a separate, harmless intent ([onTap], e.g. "open review"). TalkBack users get
 * the send as a named accessibility action because holding is awkward with a screen reader.
 */
@Composable
fun HoldToSend(
  onComplete: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onTap: (() -> Unit)? = null,
  tapLabel: String = "Open",
  holdLabel: String = "Hold to send",
  ticks: Int = 3,
  onProgress: ((Float) -> Unit)? = null,
  content: @Composable BoxScope.(progress: Float) -> Unit
) {
  val motion = Ramisa.motion
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val progress = remember { Animatable(0f) }
  val latestComplete by rememberUpdatedState(onComplete)
  val latestTap by rememberUpdatedState(onTap)
  if (onProgress != null) LaunchedEffect(onProgress) { snapshotFlow { progress.value }.collect { onProgress(it) } }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = holdLabel
        stateDescription = if (progress.value > 0f) "${(progress.value * 100).toInt()}%" else ""
        if (!enabled) disabled()
        onTap?.let { onClick(label = tapLabel) { it(); true } }
        onLongClick(label = holdLabel) { if (enabled) latestComplete(); enabled }
        if (enabled) customActions = listOf(CustomAccessibilityAction(holdLabel) { latestComplete(); true })
      }
      .pointerInput(enabled) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val downAt = SystemClock.uptimeMillis()
          if (!enabled) {
            waitForUpOrCancellation()?.let { latestTap?.invoke() }
            return@awaitEachGesture
          }
          var completed = false
          view.tick(HapticFeedbackConstants.VIRTUAL_KEY)
          val fill: Job = scope.launch(UnscaledMotion) {
            val remaining = ((1f - progress.value) * motion.holdToSendMillis).toInt()
            progress.animateTo(1f, tween(remaining, easing = LinearEasing))
            completed = true
            view.confirm()
            latestComplete()
          }
          val haptics: Job = scope.launch {
            val step = motion.holdToSendMillis.toLong() / (ticks + 1)
            repeat(ticks) {
              delay(step)
              view.tick(HapticFeedbackConstants.CLOCK_TICK)
            }
          }
          val released = holdUntilReleased(down)
          haptics.cancel()
          if (!completed) {
            fill.cancel()
            val heldFor = SystemClock.uptimeMillis() - downAt
            if (released && heldFor < viewConfiguration.longPressTimeoutMillis) latestTap?.invoke()
          }
          scope.launch {
            if (completed) delay(400)
            progress.animateTo(0f, tween(if (motion.enabled) motion.standard else 0, easing = FastOutSlowInEasing))
          }
        }
      }
  ) {
    content(progress.value)
  }
}

/**
 * Waits for the finger to lift, claiming its movement meanwhile. Without this a scrolling parent
 * takes the gesture as soon as the thumb drifts a few dp, and a shaking hand could never send.
 * Sliding right off the target still cancels. Returns true if released on the target.
 */
private suspend fun AwaitPointerEventScope.holdUntilReleased(down: PointerInputChange): Boolean {
  down.consume()
  while (true) {
    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return false
    if (!change.pressed) {
      change.consume()
      return true
    }
    if (change.isOutOfBounds(size, extendedTouchPadding)) return false
    change.consume()
  }
}

/** Keeps the 1.5 s safety hold unscaled even when system/accessibility animations are turned off. */
private object UnscaledMotion : MotionDurationScale {
  override val scaleFactor: Float = 1f
}

/** Light tick on supported devices; silent where the user disabled touch feedback. */
private fun View.tick(constant: Int) {
  performHapticFeedback(constant)
}

private fun View.confirm() {
  val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
    else HapticFeedbackConstants.LONG_PRESS
  performHapticFeedback(constant)
}
