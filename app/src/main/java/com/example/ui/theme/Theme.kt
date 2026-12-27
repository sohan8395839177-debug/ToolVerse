package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object TvGradients {
    val Primary: Brush = Brush.linearGradient(listOf(TvPrimary, TvSecondary))
    val Hero: Brush = Brush.linearGradient(listOf(TvPrimary, TvHeroMid, TvSecondary))
    val SoftLight: Brush = Brush.linearGradient(listOf(TvLightSecondaryBackground, TvSecondaryContainerLight))
    val SoftDark: Brush = Brush.linearGradient(listOf(TvDarkSurface, TvDarkSurfaceElevated))
    val PrimaryDark: Brush = Brush.linearGradient(listOf(TvPrimaryLight, TvSecondaryLight))
}

private val ToolVerseLightColorScheme = lightColorScheme(
    primary = TvPrimary,
    onPrimary = Color.White,
    primaryContainer = TvPrimaryContainerLight,
    onPrimaryContainer = TvPrimaryDark,
    secondary = TvSecondary,
    onSecondary = Color.White,
    secondaryContainer = TvSecondaryContainerLight,
    onSecondaryContainer = Color(0xFF1D4ED8),
    tertiary = TvLavender,
    onTertiary = Color.White,
    background = TvLightBackground,
    onBackground = TvLightTextPrimary,
    surface = TvLightSurface,
    onSurface = TvLightTextPrimary,
    surfaceVariant = TvLightSurfaceVariant,
    onSurfaceVariant = TvLightTextSecondary,
    surfaceContainerLowest = TvLightSurface,
    surfaceContainerLow = TvLightInputBackground,
    surfaceContainer = TvLightSurface,
    surfaceContainerHigh = TvLightSecondaryBackground,
    surfaceContainerHighest = Color(0xFFE5E1FB),
    outline = TvLightOutline,
    outlineVariant = TvLightOutlineVariant,
    error = TvError,
    onError = Color.White,
    errorContainer = TvErrorContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

private val ToolVerseDarkColorScheme = darkColorScheme(
    primary = TvPrimaryLight,
    onPrimary = Color(0xFF100C2E),
    primaryContainer = TvPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFE4DFFF),
    secondary = TvSecondaryLight,
    onSecondary = Color(0xFF0A2247),
    secondaryContainer = TvSecondaryContainerDark,
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = TvLavender,
    onTertiary = Color(0xFF1E1348),
    background = TvDarkBackground,
    onBackground = TvDarkTextPrimary,
    surface = TvDarkSurface,
    onSurface = TvDarkTextPrimary,
    surfaceVariant = TvDarkSurfaceVariant,
    onSurfaceVariant = TvDarkTextSecondary,
    surfaceContainerLowest = Color(0xFF0C0F1B),
    surfaceContainerLow = Color(0xFF14182A),
    surfaceContainer = TvDarkSurface,
    surfaceContainerHigh = TvDarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF282F4F),
    outline = TvDarkOutline,
    outlineVariant = TvDarkOutlineVariant,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = TvErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

val ToolVerseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ToolVerseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ToolVerseDarkColorScheme else ToolVerseLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ToolVerseShapes,
        content = content
    )
}
