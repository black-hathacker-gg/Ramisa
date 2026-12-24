package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.AlarmInk
import com.example.ui.theme.Mood
import org.junit.Assert.assertTrue
import org.junit.Test

/** The background changes colour while people read, so every mood has to stay readable. */
class MoodContrastTest {
  private val moods = with(Mood) { mapOf("Rani" to Rani, "Shiuli" to Shiuli, "Beguni" to Beguni, "Akash" to Akash, "Need" to Need, "Way" to Way, "Ask" to Ask, "Safe" to Safe, "Flood" to Flood, "Plain" to Plain, "Alarm" to Alarm, "Known" to Known) }

  private fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
  }

  @Test fun text_is_readable_on_every_mood() = moods.forEach { (name, m) ->
    listOf(m, m.quiet()).forEach { mood ->
      listOf(mood.top, mood.mid, mood.bottom).forEach { sky ->
        assertTrue("$name text ${contrast(mood.ink, sky)}", contrast(mood.ink, sky) >= 4.5f)
        val card = mood.card.compositeOver(sky)
        assertTrue("$name card ${contrast(mood.ink, card)}", contrast(mood.ink, card) >= 4.5f)
      }
      assertTrue("$name button ${contrast(mood.onAccent, mood.accent)}", contrast(mood.onAccent, mood.accent) >= 4.5f)
    }
  }

  @Test fun links_and_warnings_are_readable_on_day_moods() = moods.filterValues { !it.isDark }.forEach { (name, m) ->
    listOf(m.mid, m.bottom).forEach { sky ->
      assertTrue("$name link ${contrast(m.accent, sky)}", contrast(m.accent, sky) >= 4.5f)
      assertTrue("$name warning ${contrast(AlarmInk, sky)}", contrast(AlarmInk, sky) >= 4.5f)
    }
  }

  @Test fun a_finished_hold_is_the_alarm_colour() = moods.values.forEach {
    assertTrue(it.towardAlarm(1f) == Mood.Alarm)
    assertTrue(it.towardAlarm(0f) === it)
  }
}
