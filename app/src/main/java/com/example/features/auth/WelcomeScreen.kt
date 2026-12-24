package com.example.features.auth

import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalContext
import com.example.ui.design.Orbiter
import com.example.ui.design.PlanetSystem
import com.example.ui.design.ColorPicker
import com.example.ui.theme.ColorChoice
import com.example.ui.theme.LocalMood
import com.example.ui.theme.MoodTheme
import com.example.ui.theme.UseMood
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.AppSessionManager
import com.example.ui.design.Disclosure
import com.example.ui.theme.Ramisa

/**
 * Language first, then one promise, then the actions where the thumb is. Guest is a full path:
 * nobody in danger should have to create an account.
 */
@Composable
fun WelcomeScreen(
  onNavigateToLogin: () -> Unit,
  onNavigateToRegister: () -> Unit,
  onContinueAsGuest: () -> Unit = {},
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
  errorMessage: String? = null
) {
  val isBangla by AppSessionManager.isBanglaLanguage.collectAsStateWithLifecycle()
  WelcomeLayout(isBangla, onNavigateToLogin, onNavigateToRegister, onContinueAsGuest, modifier, isLoading, errorMessage)
}

@Composable
fun WelcomeLayout(
  isBangla: Boolean,
  onNavigateToLogin: () -> Unit = {},
  onNavigateToRegister: () -> Unit = {},
  onContinueAsGuest: () -> Unit = {},
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
  errorMessage: String? = null,
  onLanguage: (Boolean) -> Unit = AppSessionManager::setBanglaLanguage
) {
  val own by ColorChoice.current.collectAsStateWithLifecycle()
  val context = LocalContext.current
  UseMood(own.mood)
  MoodTheme {
  val space = Ramisa.space
  val signals = Ramisa.signals
  Surface(modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
    // Fill the viewport when there is room (so spacers can centre the hero), scroll when there
    // isn't (small phones, 200 % font scale).
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
      val viewport = maxHeight
      Column(
        Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
          .heightIn(min = viewport).padding(horizontal = 28.dp)
      ) {
        Row(Modifier.fillMaxWidth().padding(top = space.group), horizontalArrangement = Arrangement.End) {
          LanguageSwitch(isBangla, onLanguage)
        }

        PlanetSystem(
          people = (if (isBangla) listOf("আম্মা", "ভাই", "বন্ধু") else listOf("Amma", "Bhai", "Friend")).mapIndexed { i, n -> Orbiter("w$i", n, i) },
          description = "", showNames = false,
          modifier = Modifier.fillMaxWidth().height(280.dp)
        )
        Text(
          if (isBangla) "আপনার মানুষ, সবসময় আপনার পাশে।" else "Your people, always around you.",
          style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().semantics { heading() }
        )
        Text(
          if (isBangla) "একটি গ্রহ বাছুন। এটাই আপনার রঙ।" else "Pick a planet. It sets your colour.",
          style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)
        )
        ColorPicker(own, isBangla) { ColorChoice.pick(context, it) }

        Spacer(Modifier.heightIn(min = 24.dp).weight(1f))

        Column(verticalArrangement = Arrangement.spacedBy(space.item), horizontalAlignment = Alignment.CenterHorizontally) {
          Button(
            onClick = onNavigateToRegister,
            enabled = !isLoading,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).testTag("btn_welcome_register")
          ) { Text(if (isBangla) "অ্যাকাউন্ট তৈরি করুন" else "Create account", style = MaterialTheme.typography.titleLarge) }
          OutlinedButton(
            onClick = onNavigateToLogin,
            enabled = !isLoading,
            shape = CircleShape,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("btn_welcome_login")
          ) { Text(if (isBangla) "সাইন ইন" else "Sign in", style = MaterialTheme.typography.titleLarge) }
          TextButton(
            onClick = onContinueAsGuest,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_welcome_guest")
          ) { Text(if (isBangla) "অ্যাকাউন্ট ছাড়াই চালিয়ে যান" else "Continue without an account") }
          if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
          errorMessage?.let { error ->
            Text(
              error, color = signals.alarmInk, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
              modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
          }
        }
        Disclosure(
          if (isBangla) "এই ফোনে কী থাকে" else "What stays on this phone",
          Modifier.padding(top = space.item, bottom = space.group)
        ) {
          Text(
            if (isBangla) "আপনার মানুষের তালিকা, PIN, যাত্রা ও সতর্কতার ইতিহাস এই ফোনেই থাকে। অ্যাকাউন্ট শুধু সাইন-ইন ও কমিউনিটি পোস্টের জন্য।"
            else "Your people, PIN, journeys and alert history stay on this phone. An account is only for sign-in and community posts.",
            style = MaterialTheme.typography.bodySmall, color = signals.ink2
          )
        }
      }
    }
  }
}
}

/** Two scripts side by side, each written in itself, so either reader can find theirs. */
@Composable
private fun LanguageSwitch(isBangla: Boolean, onLanguage: (Boolean) -> Unit) {
  Surface(shape = CircleShape, color = LocalMood.current.card, modifier = Modifier.testTag("welcome_language")) {
    Row(Modifier.padding(4.dp)) {
      listOf(false to "English", true to "বাংলা").forEach { (bangla, label) ->
        val selected = bangla == isBangla
        Surface(
          onClick = { onLanguage(bangla) },
          shape = CircleShape,
          color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
          contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.heightIn(min = 40.dp).semantics { this.selected = selected }
        ) {
          Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}
