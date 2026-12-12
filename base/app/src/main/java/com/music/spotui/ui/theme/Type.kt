package com.music.spotui.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.myspoti.engine.R

/**
 * CICADA type system.
 *
 *   DISPLAY / UI → Space Grotesk (variable wght 300–700, SIL OFL)
 *   LABELS       → DM Mono       (eyebrows, metadata, uppercase microcopy)
 *
 * Headings are tight and heavy, labels are monospace and letterspaced: that
 * pairing is what makes a Cicada screen read as a piece of hardware.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun grotesk(weight: Int) = Font(
    R.font.space_grotesk,
    weight = FontWeight(weight),
    variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(
        androidx.compose.ui.text.font.FontVariation.weight(weight),
    ),
)

private val ownSans = FontFamily(grotesk(400), grotesk(500), grotesk(600), grotesk(700))

/** The app's display typeface: Space Grotesk, or the phone's system font when chosen. */
val AppSans: FontFamily get() = if (com.music.spotui.data.preferences.AppFontPref.system) FontFamily.Default else ownSans

/** The label typeface: DM Mono, for eyebrows and metadata. */
val AppMono = FontFamily(
    Font(R.font.dm_mono_regular, FontWeight.Normal),
    Font(R.font.dm_mono_medium, FontWeight.Medium),
)

// Kept as an alias so existing references (Theme.kt etc.) don't break.
val Montserrat: FontFamily get() = AppSans

private fun typography(family: FontFamily): Typography {
    fun display(size: Int, spacing: Double) = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = size.sp,
        letterSpacing = spacing.sp,
    )
    val base = TextStyle(fontFamily = family)
    val semi = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold)
    val mono = TextStyle(fontFamily = AppMono)
    return Typography(
        displayLarge = display(56, -2.6),
        displayMedium = display(40, -1.8),
        displaySmall = display(30, -1.2),
        headlineLarge = display(28, -1.0),
        headlineMedium = display(24, -0.8),
        headlineSmall = display(20, -0.6),
        titleLarge = semi.copy(fontSize = 20.sp, letterSpacing = (-0.4).sp),
        titleMedium = semi.copy(fontSize = 16.sp, letterSpacing = (-0.2).sp),
        titleSmall = semi.copy(fontSize = 14.sp, letterSpacing = (-0.1).sp),
        bodyLarge = base.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = base.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = base.copy(fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = mono.copy(fontSize = 12.sp, letterSpacing = 1.1.sp),
        labelMedium = mono.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
        labelSmall = mono.copy(fontSize = 9.sp, letterSpacing = 0.7.sp),
    )
}

private val ownTypography by lazy { typography(ownSans) }
private val systemTypography by lazy { typography(FontFamily.Default) }

val Typography: Typography get() = if (com.music.spotui.data.preferences.AppFontPref.system) systemTypography else ownTypography
