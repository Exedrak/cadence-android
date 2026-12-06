package dev.exedrak.cadence.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors =
    lightColorScheme(
        primary = TealPrimaryLight,
        onPrimary = TealOnPrimaryLight,
        primaryContainer = TealPrimaryContainerLight,
        onPrimaryContainer = TealOnPrimaryContainerLight,
        secondary = SlateSecondaryLight,
        secondaryContainer = SlateSecondaryContainerLight,
        tertiary = AmberTertiaryLight,
        surface = SurfaceLight,
        onSurface = OnSurfaceLight,
    )

private val DarkColors =
    darkColorScheme(
        primary = TealPrimaryDark,
        onPrimary = TealOnPrimaryDark,
        primaryContainer = TealPrimaryContainerDark,
        onPrimaryContainer = TealOnPrimaryContainerDark,
        secondary = SlateSecondaryDark,
        secondaryContainer = SlateSecondaryContainerDark,
        tertiary = AmberTertiaryDark,
        surface = SurfaceDark,
        onSurface = OnSurfaceDark,
    )

/**
 * Root Material 3 theme for Cadence.
 *
 * Uses wallpaper-based dynamic color on Android 12+ when [dynamicColor] is enabled,
 * falling back to the brand palette otherwise.
 */
@Composable
fun CadenceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = cadenceColorScheme(darkTheme = darkTheme, dynamicColor = dynamicColor),
        typography = CadenceTypography,
        content = content,
    )
}

@Composable
private fun cadenceColorScheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
): ColorScheme {
    val useDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (useDynamicColor) {
        val context = LocalContext.current
        return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return if (darkTheme) DarkColors else LightColors
}
