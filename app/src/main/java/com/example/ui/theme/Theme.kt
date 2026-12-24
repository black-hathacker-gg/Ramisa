package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DayScheme = lightColorScheme(
  primary = Rani,
  onPrimary = Color.White,
  primaryContainer = Petal,
  onPrimaryContainer = Plum,
  inversePrimary = NightInk,
  secondary = Rani,
  onSecondary = Color.White,
  secondaryContainer = Petal,
  onSecondaryContainer = Plum,
  tertiary = Alarm,
  onTertiary = Color.White,
  tertiaryContainer = AlarmWash,
  onTertiaryContainer = AlarmDeep,
  background = Cream,
  onBackground = Plum,
  surface = Color.White,
  onSurface = Plum,
  surfaceVariant = Petal,
  onSurfaceVariant = PlumSoft,
  surfaceTint = Color.Transparent,         // no tonal tint: the gradient behind is the colour
  surfaceContainerLowest = Color.White,
  surfaceContainerLow = Color.White,
  surfaceContainer = Color.White,
  surfaceContainerHigh = Petal,
  surfaceContainerHighest = Petal,
  surfaceBright = Cream,
  surfaceDim = Petal,
  inverseSurface = Plum,
  inverseOnSurface = Cream,
  outline = PlumFaint,
  outlineVariant = Hairline,
  scrim = Color(0x99000000),
  error = Alarm,
  onError = Color.White,
  errorContainer = AlarmWash,
  onErrorContainer = AlarmDeep
)

private val NightScheme = darkColorScheme(
  primary = RaniBright,
  onPrimary = Night,
  primaryContainer = NightSunken,
  onPrimaryContainer = NightInk,
  inversePrimary = Plum,
  secondary = RaniBright,
  onSecondary = Night,
  secondaryContainer = NightSunken,
  onSecondaryContainer = NightInk,
  tertiary = AlarmBright,
  onTertiary = Night,
  tertiaryContainer = Color(0xFF4A1A2C),
  onTertiaryContainer = Color(0xFFFFD6CD),
  background = Night,
  onBackground = NightInk,
  surface = NightRaised,
  onSurface = NightInk,
  surfaceVariant = NightSunken,
  onSurfaceVariant = NightInk2,
  surfaceTint = Color.Transparent,
  surfaceContainerLowest = Night,
  surfaceContainerLow = NightRaised,
  surfaceContainer = NightRaised,
  surfaceContainerHigh = NightSunken,
  surfaceContainerHighest = NightSunken,
  surfaceBright = NightSunken,
  surfaceDim = Night,
  inverseSurface = NightInk,
  inverseOnSurface = Night,
  outline = NightInk3,
  outlineVariant = NightHairline,
  scrim = Color(0xCC000000),
  error = AlarmBright,
  onError = Night,
  errorContainer = Color(0xFF4A1A2C),
  onErrorContainer = Color(0xFFFFD6CD)
)

/** Signal colours Material has no slot for. Read via `Ramisa.signals`. */
@Immutable
data class Signals(
  /** Fill for the SOS control and alarm surfaces. */
  val alarm: Color,
  val onAlarm: Color,
  /** Alarm-coloured text and icons on the page background. */
  val alarmInk: Color,
  val alarmWash: Color,
  val safe: Color,
  val safeWash: Color,
  val attention: Color,
  val attentionWash: Color,
  val hairline: Color,
  val ink2: Color,
  val ink3: Color,
  val isNight: Boolean
)

private val LightSignals = Signals(
  alarm = Alarm, onAlarm = Color.White, alarmInk = Alarm, alarmWash = AlarmWash,
  safe = Leaf, safeWash = LeafWash,
  attention = MarigoldInk, attentionWash = MarigoldWash,
  hairline = Hairline, ink2 = PlumSoft, ink3 = PlumFaint, isNight = false
)

private val NightSignals = Signals(
  alarm = Alarm, onAlarm = Color.White, alarmInk = AlarmBright, alarmWash = Color(0xFF4A1A2C),
  safe = Color(0xFF9FF0CC), safeWash = Color(0xFF1E4A45),
  attention = Marigold, attentionWash = Color(0xFF4A2C1E),
  hairline = NightHairline, ink2 = NightInk2, ink3 = NightInk3, isNight = true
)

/*
 * Spacing is a 4-pt grid. Names describe intent, not size, so a screen reads as
 * "gutter / group / item" instead of a pile of magic numbers.
 */
@Immutable
data class Space(
  val hair: Dp = 4.dp,
  val item: Dp = 8.dp,
  val row: Dp = 12.dp,
  val group: Dp = 16.dp,
  val gutter: Dp = 20.dp,
  val section: Dp = 32.dp,
  val stage: Dp = 48.dp
)

/** Durations shared by the whole app. */
@Immutable
data class Motion(
  /** Long enough to rule out brushes and pocket taps (≈3× the platform long-press timeout). */
  val holdToSendMillis: Int = 1_500,
  val quick: Int = 160,
  val standard: Int = 280,
  val emphasized: Int = 450,
  /** False when the user turned animations off in system settings. */
  val enabled: Boolean = true
)

private val LocalSignals = staticCompositionLocalOf { LightSignals }
private val LocalSpace = staticCompositionLocalOf { Space() }
private val LocalMotion = staticCompositionLocalOf { Motion() }

object Ramisa {
  val signals: Signals @Composable get() = LocalSignals.current
  val space: Space @Composable get() = LocalSpace.current
  val motion: Motion @Composable get() = LocalMotion.current
}

val RamisaShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(16.dp),
  medium = RoundedCornerShape(22.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(34.dp)
)

/**
 * Day by default, whatever the phone's setting: several older screens still hard-code day colours and
 * become unreadable at night. Switch the default to isSystemInDarkTheme() once they are redrawn
 * (check with the *_dark renders in DesignShowcaseTest).
 */
@Composable
fun RamisaTheme(
  darkTheme: Boolean = false,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val motionEnabled = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }.getOrDefault(true)
  }
  val own by ColorChoice.current.collectAsState()
  CompositionLocalProvider(
    LocalSignals provides if (darkTheme) NightSignals else LightSignals,
    LocalSpace provides Space(),
    LocalMotion provides Motion(enabled = motionEnabled)
  ) {
    MaterialTheme(
      colorScheme = if (darkTheme) NightScheme else DayScheme.copy(primary = own.mood.accent, secondary = own.mood.accent),
      typography = Typography,
      shapes = RamisaShapes,
      content = content
    )
  }
}

/**
 * Material colours taken from the sky behind the screen. The page background is transparent, so a
 * screen placed inside [Sky] shows the gradient without any change of its own.
 */
@Composable
fun MoodTheme(mood: Mood = LocalMood.current, content: @Composable () -> Unit) {
  val base = MaterialTheme.colorScheme
  val sheet = if (mood.isDark) lerp(mood.bottom, Color.Black, 0.18f) else lerp(mood.bottom, Color.White, 0.6f)
  val well = if (mood.isDark) mood.card else lerp(mood.mid, Color.White, 0.55f)
  val signals = Ramisa.signals.copy(
    ink2 = mood.ink.copy(alpha = if (mood.isDark) 0.92f else 0.84f), ink3 = mood.ink.copy(alpha = 0.5f), hairline = mood.ink.copy(alpha = 0.16f),
    alarmInk = if (mood.isDark) Color(0xFFFFDDE1) else AlarmInk, attention = if (mood.isDark) Gold else MarigoldInk,
    safe = if (mood.isDark) mood.accent else Leaf, isNight = mood.isDark
  )
  CompositionLocalProvider(LocalSignals provides signals) {
    MaterialTheme(
      colorScheme = base.copy(
        primary = mood.accent, onPrimary = mood.onAccent, primaryContainer = well, onPrimaryContainer = mood.ink,
        secondary = mood.accent, onSecondary = mood.onAccent, secondaryContainer = if (mood.isDark) mood.ink.copy(alpha = 0.26f) else lerp(mood.mid, Color.White, 0.3f), onSecondaryContainer = mood.ink,
        tertiary = signals.attention, onTertiary = if (mood.isDark) mood.bottom else Color.White,
        tertiaryContainer = if (mood.isDark) mood.card else signals.attentionWash, onTertiaryContainer = mood.ink,
        background = Color.Transparent, onBackground = mood.ink, surface = sheet, onSurface = mood.ink,
        surfaceVariant = well, onSurfaceVariant = signals.ink2,
        surfaceContainerLowest = sheet, surfaceContainerLow = sheet, surfaceContainer = sheet, surfaceContainerHigh = sheet, surfaceContainerHighest = well,
        error = signals.alarmInk, onError = if (mood.isDark) mood.bottom else Color.White,
        errorContainer = if (mood.isDark) mood.card else AlarmWash, onErrorContainer = if (mood.isDark) signals.alarmInk else AlarmDeep,
        outline = mood.ink.copy(alpha = 0.6f), outlineVariant = signals.hairline
      ),
      typography = MaterialTheme.typography, shapes = MaterialTheme.shapes
    ) { CompositionLocalProvider(LocalContentColor provides mood.ink, content = content) }
  }
}

/** A dark theme for overlays that must not light up the room. */
@Composable
fun NightSurfaceTheme(content: @Composable () -> Unit) = RamisaTheme(darkTheme = true, content = content)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  RamisaTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
