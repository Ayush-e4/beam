package app.beam.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LocalBeamColors = staticCompositionLocalOf { LightBeamColors }
private val LocalBeamType = staticCompositionLocalOf { beamType }
private val LocalStill = staticCompositionLocalOf { false }

/**
 * Beamline: Beam's own palette, type and shapes on every Android version (no wallpaper
 * colours, so the laser always means the same thing). Light by default, like the web app.
 */
@Composable
fun BeamTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (dark) DarkBeamColors else LightBeamColors
    val context = LocalContext.current
    val still = remember(context) { animationsOff(context) }
    SystemBarIcons(dark)
    CompositionLocalProvider(
        LocalBeamColors provides colors,
        LocalBeamType provides beamType,
        LocalStill provides still
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(dark),
            typography = beamTypography,
            shapes = beamShapes,
            content = content
        )
    }
}

/** Reads the current Beamline theme, like [MaterialTheme] does for Material's. */
object BeamTheme {
    val colors: BeamColors
        @Composable @ReadOnlyComposable
        get() = LocalBeamColors.current

    val type: BeamType
        @Composable @ReadOnlyComposable
        get() = LocalBeamType.current

    /** True when animations are off: show each state without moving anything. */
    val still: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalStill.current
}

/** Dark status and navigation bar icons on the light theme, light ones on the dark. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/** Material components drawn in Beamline colours: ink for primary, the laser as tertiary. */
private fun BeamColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = ink,
        onPrimary = onInk,
        primaryContainer = sunken,
        onPrimaryContainer = ink,
        secondary = text2,
        onSecondary = paper,
        tertiary = laser,
        onTertiary = onLaser,
        tertiaryContainer = laserTint,
        onTertiaryContainer = laserText,
        background = ground,
        onBackground = ink,
        surface = paper,
        onSurface = ink,
        surfaceVariant = sunken,
        onSurfaceVariant = text2,
        surfaceContainerLowest = paper,
        surfaceContainerLow = paper,
        surfaceContainer = paper,
        surfaceContainerHigh = paper,
        surfaceContainerHighest = sunken,
        outline = control,
        outlineVariant = hairline,
        error = danger,
        onError = onInk,
        errorContainer = dangerTint,
        onErrorContainer = danger,
        scrim = ink.copy(alpha = SCRIM_ALPHA)
    )
}

private const val SCRIM_ALPHA = 0.4f
