package com.example.features.guide

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.SafetyTip
import com.example.domain.model.TipCategory
import com.example.features.defense.SelfDefenseContent
import com.example.features.defense.SelfDefenseViewModel
import com.example.features.firstaid.FirstAidContent
import com.example.features.firstaid.FirstAidViewModel
import com.example.features.wellness.WellnessContent
import com.example.features.wellness.WellnessViewModel
import com.example.ui.design.FilterChip

private enum class GuideHubTab(val label: String) {
  SAFETY_RIGHTS("Safety & Rights"),
  FIRST_AID("First Aid"),
  SELF_DEFENSE("Self-Defense"),
  WELLNESS("Wellness & Helplines")
}

/**
 * Unified hub for static, source-attributed emergency guidance
 * (replaces separate SafetyGuide, FirstAid, SelfDefense, and Wellness screens).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyGuideScreen(
  viewModel: SafetyGuideViewModel,
  onNavigateBack: () -> Unit,
  initialTab: Int = 0,
  firstAidViewModel: FirstAidViewModel = viewModel(),
  selfDefenseViewModel: SelfDefenseViewModel = viewModel(),
  wellnessViewModel: WellnessViewModel = viewModel(),
  modifier: Modifier = Modifier
) {
  val uiState by viewModel.uiState.collectAsState()
  var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Reviewed Guides & First Aid",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
        },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
    ) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
          Text(
            text = "Reviewed static guidance from institutional sources — not AI-generated. Dial 999 in medical or immediate danger.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer
          )
        }
      }

      ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
        GuideHubTab.entries.forEachIndexed { index, tab ->
          Tab(
            selected = selectedTab == index,
            onClick = { selectedTab = index },
            text = { Text(tab.label) },
            modifier = Modifier.testTag("tab_guide_${tab.name.lowercase()}")
          )
        }
      }

      when (GuideHubTab.entries[selectedTab]) {
        GuideHubTab.SAFETY_RIGHTS -> {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 18.dp)
          ) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              FilterChip(
                selected = uiState.selectedCategory == null,
                onClick = { viewModel.selectCategory(null) },
                label = { Text("All", fontSize = 11.sp) }
              )
              FilterChip(
                selected = uiState.selectedCategory == TipCategory.LEGAL_RIGHTS,
                onClick = { viewModel.selectCategory(TipCategory.LEGAL_RIGHTS) },
                label = { Text("Legal Rights", fontSize = 11.sp) }
              )
              FilterChip(
                selected = uiState.selectedCategory == TipCategory.TRANSIT,
                onClick = { viewModel.selectCategory(TipCategory.TRANSIT) },
                label = { Text("Transit", fontSize = 11.sp) }
              )
              FilterChip(
                selected = uiState.selectedCategory == TipCategory.CYBER_SAFETY,
                onClick = { viewModel.selectCategory(TipCategory.CYBER_SAFETY) },
                label = { Text("Cyber", fontSize = 11.sp) }
              )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              items(uiState.tips, key = { it.id }) { tip ->
                SafetyTipCard(
                  tip = tip,
                  isExpanded = uiState.expandedTipId == tip.id,
                  onToggle = { viewModel.toggleExpand(tip.id) }
                )
              }
              item { Spacer(modifier = Modifier.height(24.dp)) }
            }
          }
        }
        GuideHubTab.FIRST_AID -> FirstAidContent(
          viewModel = firstAidViewModel,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
        GuideHubTab.SELF_DEFENSE -> SelfDefenseContent(
          viewModel = selfDefenseViewModel,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
        GuideHubTab.WELLNESS -> WellnessContent(
          viewModel = wellnessViewModel,
          modifier = Modifier.fillMaxSize().padding(top = 8.dp)
        )
      }
    }
  }
}

@Composable
private fun SafetyTipCard(
  tip: SafetyTip,
  isExpanded: Boolean,
  onToggle: () -> Unit
) {
  val (icon: ImageVector, categoryLabel: String) = when (tip.category) {
    TipCategory.TRANSIT -> Icons.Default.DirectionsBus to "TRANSIT SAFETY"
    TipCategory.STREET_SAFETY -> Icons.Default.Security to "STREET SAFETY"
    TipCategory.LEGAL_RIGHTS -> Icons.Default.Gavel to "BD LEGAL ACT"
    TipCategory.CYBER_SAFETY -> Icons.Default.Lock to "CYBER SECURITY"
    TipCategory.FIRST_AID -> Icons.Default.HealthAndSafety to "FIRST AID"
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onToggle)
      .testTag("safety_tip_card_${tip.id}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.primaryContainer
        ) {
          Text(
            text = "$categoryLabel · ${tip.lastReviewed}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        Icon(
          imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(verticalAlignment = Alignment.Top) {
        Box(
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = tip.titleEn,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = tip.titleBn,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = tip.summaryEn,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = "Detailed Guidelines:",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = tip.detailsEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
          )

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "বাংলা নির্দেশিকা:",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = tip.detailsBn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Trusted Source: ${tip.sourceOrganization}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              if (tip.legalActRef != null) {
                Text(
                  text = "Reference: ${tip.legalActRef}",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    }
  }
}
