package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Fixed colours. The changing ones, which follow what is happening, are in Mood.kt.
 * Colour never carries a message alone: a status always has words and a planet or line shape too.
 */

val Cream = Color(0xFFFFF7F2)
val Petal = Color(0xFFFFE6EF)
val Plum = Color(0xFF3D0A28)            // text
val PlumSoft = Color(0xFF75415C)        // secondary text
val PlumFaint = Color(0xFFB48CA0)       // decorative and disabled only, never for reading
val Hairline = Color(0xFFF2CFDE)

val Night = Color(0xFF2B0D3B)
val NightRaised = Color(0xFF431651)
val NightSunken = Color(0xFF58205F)
val NightInk = Color(0xFFFFF1F6)
val NightInk2 = Color(0xFFE8C3DB)
val NightInk3 = Color(0xFFA9789F)
val NightHairline = Color(0xFF6B3172)

val Rani = Color(0xFFB30055)
val RaniBright = Color(0xFFFFC4DC)
val RaniDeep = Color(0xFF86003F)

/** SOS and failures only. */
val Alarm = Color(0xFFC9102F)
/** Warning text straight on the coloured sky, where [Alarm] is too pale to read. */
val AlarmInk = Color(0xFF6A001A)
val AlarmBright = Color(0xFFFFB3BC)
val AlarmDeep = Color(0xFF8E0018)
val AlarmWash = Color(0xFFFFE1E3)

val Marigold = Color(0xFFFFB93A)
val MarigoldInk = Color(0xFF8F4500)
val MarigoldWash = Color(0xFFFFEFCF)

val Leaf = Color(0xFF00664A)
val LeafWash = Color(0xFFDDF6E8)

/** A delivered message. */
val Gold = Color(0xFFFFC85C)

// ── Names used by screens that have not been redrawn ──────────────────────────────────
val PinkPrimary = Rani
val PinkPrimaryDark = RaniDeep
val PinkPrimaryLight = Hairline
val PinkContainer = Petal
val OnPinkContainer = Plum

val PinkHeaderPrimary = Rani
val PinkHeaderGradientStart = Rani
val PinkHeaderGradientEnd = RaniDeep
val PinkAccentLilac = Petal
val PinkBorderSubtle = Hairline

val SafetyPinkAlert = Alarm
val SafetyPinkAlertDark = AlarmDeep
val SafetyPinkAlertContainer = AlarmWash

val SafetyRedPrimary = Alarm
val SafetyRedLight = AlarmBright
val SafetyRedDark = AlarmDeep
val SafetyRedContainer = AlarmWash
val OnSafetyRedContainer = AlarmDeep

val SurfaceLight = Cream
val SurfaceVariantLight = Petal
val SurfaceCardLight = Color.White
val TextPrimaryLight = Plum
val TextSecondaryLight = PlumSoft
val SurfaceOutline = PlumFaint
val SurfaceOutlineSubtle = Hairline

val InfoTeal = Color(0xFF00647A)
val InfoTealContainer = Color(0xFFDDF3F6)

val SurfaceDark = Night
val SurfaceVariantDark = NightSunken
val SurfaceCardDark = NightRaised
val TextPrimaryDark = NightInk
val TextSecondaryDark = NightInk2

val SafeGreenPrimary = Leaf
val SafeGreenDark = Color(0xFF004B36)
val SafeGreenContainer = LeafWash
val OnSafeGreenContainer = Color(0xFF004B36)

val WarningAmber = MarigoldInk
val WarningAmberContainer = MarigoldWash

val SlateBlue = PlumSoft
val SlateBlueContainer = Petal
