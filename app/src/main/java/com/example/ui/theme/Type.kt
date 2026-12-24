package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R

/*
 * Baloo Da 2 for headings and Anek Bangla for reading (both Ek Type, SIL OFL). Each draws Bangla and
 * Latin as one family, so switching language keeps the same look. Bundled, because a safety app has
 * to look right with no network.
 */
val Anek = FontFamily(
  Font(R.font.anek_bangla_regular, FontWeight.Normal),
  Font(R.font.anek_bangla_medium, FontWeight.Medium),
  Font(R.font.anek_bangla_semibold, FontWeight.SemiBold)
)
val Baloo = FontFamily(
  Font(R.font.baloo_da_semibold, FontWeight.SemiBold),
  Font(R.font.baloo_da_bold, FontWeight.Bold),
  Font(R.font.baloo_da_extrabold, FontWeight.ExtraBold)
)

private val Balanced = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: TextUnit = 0.sp, tabular: Boolean = false, round: Boolean = false) = TextStyle(
  fontFamily = if (round) Baloo else Anek,
  fontWeight = weight,
  fontSize = size.sp,
  lineHeight = line.sp,
  letterSpacing = tracking,
  fontFeatureSettings = if (tabular) "tnum" else null,
  lineHeightStyle = Balanced,
  platformStyle = PlatformTextStyle(includeFontPadding = false),
  lineBreak = if (round) LineBreak.Heading else LineBreak.Paragraph   // no orphaned last word in headlines
)

val Typography = Typography(
  displayLarge = style(64, 66, FontWeight.ExtraBold, (-1).sp, tabular = true, round = true),
  displayMedium = style(46, 50, FontWeight.ExtraBold, (-0.6).sp, tabular = true, round = true),
  displaySmall = style(36, 42, FontWeight.Bold, (-0.5).sp, round = true),
  headlineLarge = style(32, 38, FontWeight.Bold, (-0.4).sp, round = true),
  headlineMedium = style(26, 33, FontWeight.Bold, (-0.3).sp, round = true),
  headlineSmall = style(22, 29, FontWeight.Bold, (-0.2).sp, round = true),
  titleLarge = style(21, 28, FontWeight.SemiBold, round = true),
  titleMedium = style(19, 26, FontWeight.SemiBold),
  titleSmall = style(17, 24, FontWeight.SemiBold),
  bodyLarge = style(17, 26, FontWeight.Normal),
  bodyMedium = style(16, 23, FontWeight.Normal),
  bodySmall = style(14, 20, FontWeight.Normal),
  labelLarge = style(16, 22, FontWeight.SemiBold),
  labelMedium = style(14, 19, FontWeight.Medium),
  labelSmall = style(13, 17, FontWeight.Medium)
)
