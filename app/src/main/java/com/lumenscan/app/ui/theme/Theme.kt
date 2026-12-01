package com.lumenscan.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.lumenscan.app.data.prefs.AppearanceMode

val LocalLumenPalette = staticCompositionLocalOf { LightPalette }

/** UI-018 … UI-020: light, dark and system appearance, all driven from DataStore. */
object LumenTheme {
    val palette: LumenPalette
        @Composable @ReadOnlyComposable get() = LocalLumenPalette.current
}

private val LumenShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun LumenTheme(
    appearance: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (appearance) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette

    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.textPrimary,
            secondary = palette.accentSecondary,
            background = palette.backgroundBottom,
            onBackground = palette.textPrimary,
            surface = palette.glassStrong,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glass,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorder,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = androidx.compose.ui.graphics.Color.White,
            secondary = palette.accentSecondary,
            background = palette.backgroundTop,
            onBackground = palette.textPrimary,
            surface = palette.glassStrong,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glass,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorder,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalLumenPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LumenTypography,
            shapes = LumenShapes,
            content = content
        )
    }
}
