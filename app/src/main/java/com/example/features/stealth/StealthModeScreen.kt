package com.example.features.stealth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.utils.GhostModeManager
import com.example.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StealthModeScreen(
  viewModel: StealthModeViewModel,
  onTriggerSilentSos: () -> Unit,
  onExitStealthToHome: () -> Unit,
  modifier: Modifier = Modifier
) {
  val uiState by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  var showHintSheet by remember { mutableStateOf(false) }
  var emergencyPin by remember { mutableStateOf<String?>(null) }
  var savedProfileRead by remember { mutableStateOf(false) }

  LaunchedEffect(context) {
    val profiles = withContext(Dispatchers.IO) {
      AppDatabase.getDatabase(context.applicationContext).userDao().getProfile()
    }
    profiles.catch { savedProfileRead = false }.collect { profile ->
      emergencyPin = profile?.emergencyPin?.takeIf(String::isNotBlank)
      savedProfileRead = true
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Calculator",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
          )
        },
        actions = {
          IconButton(
            onClick = { showHintSheet = !showHintSheet },
            modifier = Modifier.testTag("btn_stealth_info")
          ) {
            Icon(
              imageVector = Icons.Default.Info,
              contentDescription = "Calculator help",
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onBackground,
          navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          actionIconContentColor = MaterialTheme.colorScheme.onBackground
        )
      )
    },
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
        .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Hints Dropdown (plain grey palette so the calculator disguise shows no RAMISA colors)
      AnimatedVisibility(visible = showHintSheet) {
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag("stealth_hint_card"),
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(6.dp))
              Text(
                text = "Calculator shortcuts",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Text(
              text = "Enter 999 or 911 and tap = to open SOS review.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (emergencyPin != null) {
              Text(
                text = "Enter your emergency PIN and tap = to open RAMISA.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            } else if (savedProfileRead) {
              Text("Set an emergency PIN in RAMISA before enabling camouflage.")
              Button(onClick = {
                GhostModeManager.setGhostMode(context, false)
                onExitStealthToHome()
              }) { Text("Open RAMISA") }
            }
          }
        }
      }

      // Display Screen
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(vertical = 12.dp)
          .testTag("calc_display_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.Bottom
        ) {
          if (uiState.formulaText.isNotEmpty()) {
            Text(
              text = uiState.formulaText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
          }

          Text(
            text = uiState.displayText,
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.testTag("calc_display_text")
          )

        }
      }

      // Keypad Layout (plain grey, so it looks like any other calculator)
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Row 1: C, ( ), %, ÷
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CalcKey(text = "C", isSpecial = true, onClick = { viewModel.onClear() }, modifier = Modifier.weight(1f), testTag = "key_clear")
          CalcKey(text = "±", isSpecial = true, onClick = viewModel::changeSign, modifier = Modifier.weight(1f), testTag = "key_plus_minus")
          CalcKey(text = "%", isSpecial = true, onClick = viewModel::percent, modifier = Modifier.weight(1f), testTag = "key_percent")
          CalcKey(text = "÷", isOperator = true, onClick = { viewModel.onOperator("÷") }, modifier = Modifier.weight(1f), testTag = "key_div")
        }

        // Row 2: 7, 8, 9, ×
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CalcKey(text = "7", onClick = { viewModel.onDigit("7") }, modifier = Modifier.weight(1f), testTag = "key_7")
          CalcKey(text = "8", onClick = { viewModel.onDigit("8") }, modifier = Modifier.weight(1f), testTag = "key_8")
          CalcKey(text = "9", onClick = { viewModel.onDigit("9") }, modifier = Modifier.weight(1f), testTag = "key_9")
          CalcKey(text = "×", isOperator = true, onClick = { viewModel.onOperator("×") }, modifier = Modifier.weight(1f), testTag = "key_mult")
        }

        // Row 3: 4, 5, 6, -
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CalcKey(text = "4", onClick = { viewModel.onDigit("4") }, modifier = Modifier.weight(1f), testTag = "key_4")
          CalcKey(text = "5", onClick = { viewModel.onDigit("5") }, modifier = Modifier.weight(1f), testTag = "key_5")
          CalcKey(text = "6", onClick = { viewModel.onDigit("6") }, modifier = Modifier.weight(1f), testTag = "key_6")
          CalcKey(text = "-", isOperator = true, onClick = { viewModel.onOperator("-") }, modifier = Modifier.weight(1f), testTag = "key_minus")
        }

        // Row 4: 1, 2, 3, +
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CalcKey(text = "1", onClick = { viewModel.onDigit("1") }, modifier = Modifier.weight(1f), testTag = "key_1")
          CalcKey(text = "2", onClick = { viewModel.onDigit("2") }, modifier = Modifier.weight(1f), testTag = "key_2")
          CalcKey(text = "3", onClick = { viewModel.onDigit("3") }, modifier = Modifier.weight(1f), testTag = "key_3")
          CalcKey(text = "+", isOperator = true, onClick = { viewModel.onOperator("+") }, modifier = Modifier.weight(1f), testTag = "key_plus")
        }

        // Row 5: 0, ., =
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CalcKey(text = "0", onClick = { viewModel.onDigit("0") }, modifier = Modifier.weight(2f), testTag = "key_0")
          CalcKey(text = ".", onClick = { viewModel.onDecimal() }, modifier = Modifier.weight(1f), testTag = "key_dot")
          CalcKey(
            text = "=",
            isPrimary = true,
            onClick = {
              viewModel.onEquals(
                unlockPin = emergencyPin,
                onSecretSos = onTriggerSilentSos,
                onUnlockApp = onExitStealthToHome
              )
            },
            modifier = Modifier.weight(1f),
            testTag = "key_equals"
          )
        }
      }
    }
  }
}

@Composable
private fun CalcKey(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isOperator: Boolean = false,
  isSpecial: Boolean = false,
  isPrimary: Boolean = false,
  testTag: String = ""
) {
  val bgColor = when {
    isPrimary -> MaterialTheme.colorScheme.primary
    isOperator -> MaterialTheme.colorScheme.secondaryContainer
    isSpecial -> MaterialTheme.colorScheme.surfaceVariant
    else -> MaterialTheme.colorScheme.surface
  }

  val textColor = when {
    isPrimary -> Color.White
    isOperator -> MaterialTheme.colorScheme.onSecondaryContainer
    isSpecial -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
  }

  Surface(
    modifier = modifier
      .height(64.dp)
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .testTag(testTag),
    shape = RoundedCornerShape(16.dp),
    color = bgColor,
    shadowElevation = if (isPrimary) 4.dp else 1.dp
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(
          fontWeight = if (isPrimary || isOperator) FontWeight.Bold else FontWeight.Medium,
          fontSize = 22.sp
        ),
        color = textColor
      )
    }
  }
}
