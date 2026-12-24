package com.example.ui.theme

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The colour of what is happening. One gradient lies behind the whole app and moves from mood to
 * mood. Colour never carries the message alone: every screen also says it in words.
 *
 * Text ([ink]) reaches at least 4.5:1 on all three gradient colours. Check that when adding one.
 */
@Immutable
data class Mood(val top: Color, val mid: Color, val bottom: Color, val ink: Color, val accent: Color, val onAccent: Color = Color.White, val card: Color = Color(0x9EFFFFFF)) {
  val isDark: Boolean get() = ink.luminance() > 0.5f

  /** For dense screens: the same colour with less of it. */
  fun quiet() = copy(top = lerp(mid, bottom, 0.25f), mid = lerp(mid, bottom, 0.7f))

  /** Holding SOS turns the sky red. Text switches early and quickly, so it is never grey on grey. */
  fun towardAlarm(progress: Float): Mood {
    if (progress <= 0f) return this
    val sky = (progress * 1.6f).coerceIn(0f, 1f)
    val text = ((progress - 0.12f) / 0.18f).coerceIn(0f, 1f)
    return Mood(lerp(top, Alarm.top, sky), lerp(mid, Alarm.mid, sky), lerp(bottom, Alarm.bottom, sky), lerp(ink, Alarm.ink, text), lerp(accent, Alarm.accent, text), lerp(onAccent, Alarm.onAccent, text), lerp(card, Alarm.card, text))
  }

  companion object {
    // Resting colours. The person picks one; it means all is well.
    val Rani = Mood(Color(0xFFFF7DB5), Color(0xFFFFC4DA), Color(0xFFFFF3EA), Color(0xFF3D0A28), Color(0xFFB30055))
    val Shiuli = Mood(Color(0xFFFF9270), Color(0xFFFFCDB0), Color(0xFFFFF5E8), Color(0xFF42160A), Color(0xFFA33205))
    val Beguni = Mood(Color(0xFFB59BFF), Color(0xFFE3D0FF), Color(0xFFFFF3F6), Color(0xFF25104A), Color(0xFF6A2BC4))
    val Akash = Mood(Color(0xFF74C0FF), Color(0xFFC6E2FF), Color(0xFFFDF3FA), Color(0xFF08264A), Color(0xFF0B5AA8))

    // Something needs the person, but it is not an alert.
    val Need = Mood(Color(0xFFFFB93A), Color(0xFFFFDF9C), Color(0xFFFFF6E6), Color(0xFF3E1D00), Color(0xFF8F4500))
    val Way = Mood(Color(0xFF53CBE0), Color(0xFFB9EBEC), Color(0xFFFFF0DD), Color(0xFF05303B), Color(0xFF00647A))
    val Ask = Mood(Color(0xFFFF7038), Color(0xFFFFB07A), Color(0xFFFFE9D2), Color(0xFF3B1000), Color(0xFF922700))
    val Safe = Mood(Color(0xFF6FDCAE), Color(0xFFCDF3DC), Color(0xFFFFF6EC), Color(0xFF06382A), Color(0xFF00664A))
    val Flood = Mood(Color(0xFF3F8FE8), Color(0xFF9DCBF5), Color(0xFFE9F5FB), Color(0xFF04213F), Color(0xFF084C96))

    /** No brand colour at all, for the calculator disguise. */
    val Plain = Mood(Color(0xFFDADCE2), Color(0xFFDADCE2), Color(0xFFF4F4F6), Color(0xFF1D1E22), Color(0xFF4A4F5C))

    /** Red is only ever an SOS. */
    val Alarm = Mood(Color(0xFFE00D38), Color(0xFFB80336), Color(0xFF700434), Color.White, Color.White, Color(0xFF8E0030), Color(0x383C0019))
    /** Everyone has the message: red settles into dusk. */
    val Known = Mood(Color(0xFF4B1D6B), Color(0xFF87307C), Color(0xFFB03B6C), Color.White, Color(0xFFFFE0A3), Color(0xFF4B1D3F), Color(0x3823002D))
  }
}

/** The four colours a person can pick, each with the planet that shows it. */
enum class OwnColor(val key: String, val en: String, val bn: String, val mood: Mood, val planet: Int, val swatch: Color) {
  Rani("rani", "Pink", "গোলাপি", Mood.Rani, 0, Color(0xFFFF2F8A)),
  Shiuli("shiuli", "Coral", "কমলা", Mood.Shiuli, 4, Color(0xFFFF6A3A)),
  Beguni("beguni", "Violet", "বেগুনি", Mood.Beguni, 2, Color(0xFF7D4DFF)),
  Akash("akash", "Sky", "আকাশি", Mood.Akash, 3, Color(0xFF1B8DF0))
}

/** Remembers the picked colour on this phone. */
object ColorChoice {
  private const val FILE = "ramisa_look"
  private const val KEY = "own_color"
  private val state = MutableStateFlow(OwnColor.Rani)
  val current: StateFlow<OwnColor> = state.asStateFlow()

  fun load(context: Context) {
    val saved = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
    state.value = OwnColor.entries.firstOrNull { it.key == saved } ?: OwnColor.Rani
  }

  fun pick(context: Context, color: OwnColor) {
    state.value = color
    context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, color.key).apply()
  }
}

/** What the sky should show. Screens set [mood]; a held SOS button sets [hold]. */
class SkyState(initial: Mood) {
  var mood by mutableStateOf(initial)
  var hold by mutableFloatStateOf(0f)
}

val LocalSky = staticCompositionLocalOf { SkyState(Mood.Rani) }
val LocalMood = compositionLocalOf { Mood.Rani }

/** Asks for a mood while this screen is showing. */
@Composable
fun UseMood(mood: Mood) {
  val sky = LocalSky.current
  LaunchedEffect(mood, sky) { sky.mood = mood }
}

/** Feeds a hold into the sky, and clears it when the screen leaves. */
@Composable
fun rememberSkyHold(): (Float) -> Unit {
  val sky = LocalSky.current
  DisposableEffect(sky) { onDispose { sky.hold = 0f } }
  return remember(sky) { { p: Float -> sky.hold = p } }
}

/** Paints the gradient and hands the current mood to everything inside. */
@Composable
fun Sky(modifier: Modifier = Modifier, state: SkyState = remember { SkyState(ColorChoice.current.value.mood) }, content: @Composable BoxScope.() -> Unit) {
  val target = state.mood
  val millis = if (Ramisa.motion.enabled) 700 else 0
  @Composable fun ease(c: Color) = animateColorAsState(c, tween(millis), label = "sky").value
  val mood = Mood(ease(target.top), ease(target.mid), ease(target.bottom), ease(target.ink), ease(target.accent), ease(target.onAccent), ease(target.card)).towardAlarm(state.hold)
  Box(
    modifier.fillMaxSize().drawBehind {
      drawRect(Brush.verticalGradient(0f to mood.top, 0.48f to mood.mid, 0.88f to mood.bottom))
      fun glow(c: Color, x: Float, y: Float) {
        val r = size.width * 0.6f
        drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), Offset(x, y), r), r, Offset(x, y))
      }
      glow(mood.bottom.copy(alpha = 0.55f), size.width * 0.02f, size.height * 0.3f)
      glow(mood.top.copy(alpha = 0.5f), size.width * 1.05f, size.height * 0.6f)
    }
  ) {
    CompositionLocalProvider(LocalSky provides state, LocalMood provides mood) { MoodTheme(mood) { content() } }
  }
}
