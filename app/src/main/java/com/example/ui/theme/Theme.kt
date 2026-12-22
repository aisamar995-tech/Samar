package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val SamarLightColorScheme = lightColorScheme(
    primary = SamarBluePrimary,
    onPrimary = Color.White,
    primaryContainer = SamarSkySoft,
    onPrimaryContainer = SamarBlueDeep,
    secondary = SamarCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = SamarViolet,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = Color(0xFFF0F5FF),
    surfaceContainerHigh = Color(0xFFE7EFFD),
    surfaceContainerHighest = Color(0xFFDDE8FA),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = SamarError,
    onError = Color.White
)

private val SamarDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4D8DFF),
    onPrimary = Color(0xFF061638),
    primaryContainer = Color(0xFF102A63),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF05243A),
    secondaryContainer = Color(0xFF0E344D),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF16184C),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF070C17),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = Color(0xFF1E2D47),
    surfaceContainerHighest = Color(0xFF253756),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0808)
)

val SamarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SamarEditzTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SamarDarkColorScheme else SamarLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = SamarShapes,
        content = content
    )
}
