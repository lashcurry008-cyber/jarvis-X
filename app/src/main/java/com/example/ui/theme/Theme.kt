package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class JarvisExtendedColors(
    val verified: Color,
    val warning: Color,
    val reactorGlow: Color,
    val borderSubtle: Color,
    val isDark: Boolean,
)

val LocalJarvisColors = staticCompositionLocalOf {
    JarvisExtendedColors(
        verified = VerifiedEmerald,
        warning = AmberAlert,
        reactorGlow = ArcCyan,
        borderSubtle = NavyBorder,
        isDark = true,
    )
}

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = AbyssalBlack,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyanGlow,
    secondary = ReactorBlue,
    onSecondary = Color.White,
    secondaryContainer = ReactorBlueContainer,
    onSecondaryContainer = DarkOnSurface,
    tertiary = NeonViolet,
    onTertiary = Color.White,
    background = AbyssalBlack,
    onBackground = DarkOnSurface,
    surface = DeepNavySurface,
    onSurface = DarkOnSurface,
    surfaceVariant = NavyCard,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = AbyssalBlack,
    surfaceContainerLow = DeepNavySurface,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyCardElevated,
    surfaceContainerHighest = Color(0xFF1A3158),
    outline = NavyBorder,
    outlineVariant = Color(0xFF142744),
    error = CrimsonError,
    onError = Color.White,
    errorContainer = Color(0xFF4B0F1F),
    onErrorContainer = Color(0xFFFFD9DE),
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = ArcticPrimary,
    onPrimary = Color.White,
    primaryContainer = ArcticPrimaryContainer,
    onPrimaryContainer = Color(0xFF002D5E),
    secondary = ArcticSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCF0F8),
    onSecondaryContainer = Color(0xFF003847),
    tertiary = Color(0xFF5B3CE8),
    onTertiary = Color.White,
    background = ArcticBackground,
    onBackground = ArcticOnSurface,
    surface = ArcticSurface,
    onSurface = ArcticOnSurface,
    surfaceVariant = ArcticSurfaceVariant,
    onSurfaceVariant = ArcticOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FAFF),
    surfaceContainer = Color(0xFFEBF2FC),
    surfaceContainerHigh = Color(0xFFE1ECFA),
    surfaceContainerHighest = Color(0xFFD4E3F6),
    outline = ArcticBorder,
    outlineVariant = Color(0xFFD9E4F2),
    error = Color(0xFFC62845),
    onError = Color.White,
    errorContainer = Color(0xFFFFDADE),
    onErrorContainer = Color(0xFF6B0B20),
)

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) JarvisDarkColorScheme else JarvisLightColorScheme
    val extended = if (darkTheme) {
        JarvisExtendedColors(
            verified = VerifiedEmerald,
            warning = AmberAlert,
            reactorGlow = ArcCyan,
            borderSubtle = NavyBorder,
            isDark = true,
        )
    } else {
        JarvisExtendedColors(
            verified = Color(0xFF008F4C),
            warning = Color(0xFFB87500),
            reactorGlow = ArcticPrimary,
            borderSubtle = ArcticBorder,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalJarvisColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = JarvisShapes,
            content = content,
        )
    }
}
