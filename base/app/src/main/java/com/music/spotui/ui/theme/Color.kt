package com.music.spotui.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * CICADA — AUDIO OBJECT SYSTEM palette.
 *
 * Terminal-dark brutalist: near-black page (#090A0A), paper cream for inverted
 * surfaces (#E8E5DB), one signal colour (#FF4C25). Metals are the raised greys
 * (#111312 ... #242724) and every border is one pixel of them.
 */
object Cicada {
    val Bg = Color(0xFF090A0A)
    val Surf = Color(0xFF111312)
    val Surf2 = Color(0xFF161817)
    val Line = Color(0xFF242724)
    val LineSoft = Color(0xFF1C1F1C)
    val LineHi = Color(0xFF2A2D2A)
    val Text = Color(0xFFF1EFE8)
    val Muted = Color(0xFF6B6F69)
    val Faint = Color(0xFF4E524D)
    val Dim = Color(0xFF5E625D)
    val Paper = Color(0xFFE8E5DB)
    val OnPaper = Color(0xFF0A0B0A)
    val PaperBorder = Color(0xFFB5B2A8)
    val Accent = Color(0xFFFF4C25)
    val ButtonBg = Color(0xFF141615)
    val ButtonBorder = Color(0xFF3A3D38)
    val CardBg = Color(0xFF131514)
    val CardBorder = Color(0xFF383B36)
    val ChipBg = Color(0xFF161918)
    val ChipBorder = Color(0xFF303330)
    val SearchBarBg = Color(0xFF1B1E1B)
    val TabBg = Color(0xFF151816)
    val Shadow = Color(0xFF000000)

    /** The object palette — vinyl sleeves, cassette shells, floppy spines. */
    val Palette = listOf(
        Color(0xFFE8E3D7),
        Color(0xFF7086D1),
        Color(0xFFB7C8A8),
        Color(0xFFED4B2D),
        Color(0xFFD0A13C),
        Color(0xFFC894A6),
    )
}

/** The page: CICADA's near-black, black with the AMOLED setting, or an extension's look. */
val AppBackground: Color get() =
    if (app.myspoti.power.EnergySettings.oledBlack) Color.Black
    else com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.BACKGROUND) ?: Cicada.Bg

/**
 * What a page paints behind itself: [AppBackground], or nothing while the wallpaper shows
 * (Settings > Display > Wallpaper) so it comes through.
 */
val PageFill: Color get() =
    if (com.music.spotui.data.preferences.WallpaperPref.active) Color.Transparent else AppBackground

/** The far end of a header's fade into the page: [AppBackground], or see-through while the wallpaper shows. */
val PageFade: Color get() =
    if (com.music.spotui.data.preferences.WallpaperPref.active) AppBackground.copy(alpha = 0f) else AppBackground

val GridBackground: Color get() = com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.SURFACE) ?: Cicada.Surf
/** The accent (the CICADA signal orange, or an extension's look). */
val AppPalette: Color get() = AppAccent
val AppAccent: Color get() =
    com.music.spotui.extensions.ExtensionLook.color(app.myspoti.extensions.UiStyle.ACCENT) ?: Cicada.Accent

/** Primary text and icons. */
val AppText: Color get() = com.music.spotui.extensions.ExtensionLook.themeColor("text") ?: Cicada.Text
/** Secondary text and icons. */
val AppMuted: Color get() = com.music.spotui.extensions.ExtensionLook.themeColor("muted") ?: Cicada.Muted
/** Destructive actions (delete, leave, block) and failures shown as text. */
val AppDestructive = Color(0xFFF15E6C)
/** What a tint is mixed with to make a header. */
val AppShade: Color = Cicada.Bg

/** One of the palette's raised greys: "a bit raised from the page". */
fun tone(argb: Long): Color = Color(argb)

/** The cover's colour as a page header: darkened toward black, so the title stays readable. */
fun headerTint(tint: Color, amount: Float): Color = lerp(tint, Color.Black, amount)
