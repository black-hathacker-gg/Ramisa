package com.example.ui.design

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Status and navigation bar icon colours. Called once, from the nav graph, so that two screens
 * overlapping during a transition can't restore each other's values in the wrong order.
 */
@Composable
fun SystemBarIcons(lightStatus: Boolean, lightNavigation: Boolean) {
  val view = LocalView.current
  if (view.isInEditMode) return
  SideEffect {
    val controller = view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) } ?: return@SideEffect
    controller.isAppearanceLightStatusBars = !lightStatus
    controller.isAppearanceLightNavigationBars = !lightNavigation
  }
}

/** Keeps the display awake while [active]: an alert in progress should not need an unlock. */
@Composable
fun KeepScreenOn(active: Boolean) {
  val view = LocalView.current
  DisposableEffect(active) {
    view.keepScreenOn = active
    onDispose { view.keepScreenOn = false }
  }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
