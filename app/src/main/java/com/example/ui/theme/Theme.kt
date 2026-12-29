package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = CalmTeal,
    onPrimary = Color.White,
    primaryContainer = CalmTealSoft,
    onPrimaryContainer = CalmTealOnSoft,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberSoft,
    onSecondaryContainer = WarmAmberOnSoft,
    background = CreamCanvas,
    onBackground = InkDark,
    surface = WarmWhiteCard,
    onSurface = InkDark,
    surfaceVariant = SandSurface,
    onSurfaceVariant = InkMuted,
    outline = SandBorder,
    outlineVariant = SandBorder,
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedSoft,
    onErrorContainer = AlertRedOnSoft,
)

private val DarkColors = darkColorScheme(
    primary = NightTeal,
    onPrimary = Color(0xFF062522),
    primaryContainer = NightTealSoft,
    onPrimaryContainer = NightTealOnSoft,
    secondary = NightAmber,
    onSecondary = Color(0xFF2B1900),
    secondaryContainer = NightAmberSoft,
    onSecondaryContainer = NightAmberOnSoft,
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightCard,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightInkMuted,
    outline = NightBorder,
    outlineVariant = NightBorder,
    error = NightRed,
    onError = Color(0xFF410E0B),
    errorContainer = NightRedSoft,
    onErrorContainer = NightRedOnSoft,
)

private val EasyHomeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EasyHomeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = EasyHomeTypography,
        shapes = EasyHomeShapes,
        content = content,
    )
}
