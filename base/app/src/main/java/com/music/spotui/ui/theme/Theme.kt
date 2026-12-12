package com.music.spotui.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * CICADA's palette, so the Material components that read the scheme (switches,
 * sliders, dialogs, spinners, text fields, menus) belong to the terminal: signal
 * orange on near-black, cream for inverted surfaces, one-pixel greys as outlines,
 * and no tonal tint on elevated surfaces.
 */
private fun spotifyColorScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Cicada.OnPaper,
    primaryContainer = accent,
    onPrimaryContainer = Cicada.OnPaper,
    secondary = Cicada.Paper,
    onSecondary = Cicada.OnPaper,
    secondaryContainer = Cicada.Paper,
    onSecondaryContainer = Cicada.OnPaper,
    tertiary = Cicada.Muted,
    onTertiary = Cicada.Text,
    background = AppBackground,
    onBackground = Cicada.Text,
    surface = AppBackground,
    onSurface = Cicada.Text,
    surfaceVariant = Cicada.Surf,
    onSurfaceVariant = Cicada.Muted,
    surfaceTint = Color.Transparent,
    surfaceDim = Cicada.Bg,
    surfaceBright = Cicada.Surf2,
    surfaceContainerLowest = Cicada.Bg,
    surfaceContainerLow = Cicada.Surf,
    surfaceContainer = Cicada.Surf,
    surfaceContainerHigh = Cicada.Surf2,
    surfaceContainerHighest = Cicada.Line,
    inverseSurface = Cicada.Paper,
    inverseOnSurface = Cicada.OnPaper,
    inversePrimary = accent,
    outline = Cicada.LineHi,
    outlineVariant = Cicada.Line,
    error = Color(0xFFFF6B6B),
    onError = Cicada.OnPaper,
    scrim = Color.Black,
)

@Composable
fun SpotuiTheme(
    content: @Composable () -> Unit
) {
    val energy by app.myspoti.power.EnergySettings.state.collectAsStateWithLifecycle()
    val policy = energy.policy
    androidx.compose.runtime.LaunchedEffect(policy.videoMaxHeight, policy.allowBackgroundLookups) {
        com.music.spotui.video.MusicVideoController.onEnergyPolicyChanged()
    }
    // A new wallpaper recreates the activity: its accent is read again (Material You, see DynamicColorPref).
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    androidx.compose.runtime.remember(configuration) { com.music.spotui.data.preferences.DynamicColorPref.refresh() }
    // Dark only, like Spotify: a saved choice from the withdrawn light palette is ignored.
    val visualScheme: ColorScheme = spotifyColorScheme(AppAccent)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.attributes = window.attributes.apply { preferredRefreshRate = policy.displayRefreshCap }
            window.statusBarColor = Color.Transparent.toArgb()
            // White icons on the dark palette.
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            // B19: the navigation bar was left to the system — a white band under the always-dark
            // UI (reported in the modal sheets, where the bar was opaque) with dark icons on it.
            window.navigationBarColor = Color.Transparent.toArgb()
            // Without this Android lays its own translucent scrim on a transparent bar (API 29+),
            // which showed as a differently coloured strip under the full-screen Canvas.
            window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            // Behind the first frame and under overscroll: the palette's page colour.
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(AppBackground.toArgb()))
        }
    }

    MaterialTheme(
        colorScheme = visualScheme,
        typography = Typography,
    ) {
        // Bare Text() uses LocalTextStyle, which MaterialTheme does NOT derive
        // from the typography — so provide Montserrat as the global default so
        // every screen picks it up without touching each Text call.
        // An extension's look may make the text a little smaller or larger (ui.styles.text.scale).
        val density = androidx.compose.ui.platform.LocalDensity.current
        val scale = com.music.spotui.extensions.ExtensionLook.textScale
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides
                if (scale == 1f) density else androidx.compose.ui.unit.Density(density.density, density.fontScale * scale),
        ) {
            androidx.compose.material3.ProvideTextStyle(
                value = androidx.compose.material3.LocalTextStyle.current.copy(
                    fontFamily = Montserrat,
                    letterSpacing = 0.sp,
                ),
                content = content,
            )
        }
    }
}
