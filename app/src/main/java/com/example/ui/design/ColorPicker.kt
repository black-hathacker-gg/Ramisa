package com.example.ui.design

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMood
import com.example.ui.theme.OwnColor

/** Pick a planet and the app takes its colour. */
@Composable
fun ColorPicker(selected: OwnColor, isBangla: Boolean, modifier: Modifier = Modifier, onPick: (OwnColor) -> Unit) {
  val ink = LocalMood.current.ink
  Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
    OwnColor.entries.forEach { c ->
      Box(
        Modifier.size(72.dp).clip(CircleShape).border(3.dp, if (c == selected) ink else Color.Transparent, CircleShape)
          .selectable(selected = c == selected, role = Role.RadioButton) { onPick(c) }
          .testTag("own_color_${c.key}").semantics { contentDescription = if (isBangla) c.bn else c.en },
        contentAlignment = Alignment.Center
      ) { PlanetIcon(c.planet, size = 68.dp, color = c.swatch) }
    }
  }
}
