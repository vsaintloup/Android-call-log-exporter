package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class CallTypePalette(
    val incomingFg: Color,
    val incomingBg: Color,
    val outgoingFg: Color,
    val outgoingBg: Color,
    val missedFg: Color,
    val missedBg: Color,
    val codeSurface: Color,
    val codeText: Color
)

private val LightCallTypePalette = CallTypePalette(
    incomingFg = IncomingLight,
    incomingBg = IncomingLightBg,
    outgoingFg = OutgoingLight,
    outgoingBg = OutgoingLightBg,
    missedFg = MissedLight,
    missedBg = MissedLightBg,
    codeSurface = Color(0xFF0F1E2E),
    codeText = Color(0xFFE2F1FF)
)

private val DarkCallTypePalette = CallTypePalette(
    incomingFg = IncomingDark,
    incomingBg = IncomingDarkBg,
    outgoingFg = OutgoingDark,
    outgoingBg = OutgoingDarkBg,
    missedFg = MissedDark,
    missedBg = MissedDarkBg,
    codeSurface = Color(0xFF071019),
    codeText = Color(0xFFD8ECFF)
)

val LocalCallTypePalette = staticCompositionLocalOf { LightCallTypePalette }

private val LightColorScheme = lightColorScheme(
    primary = SlateNavyPrimary,
    onPrimary = Color.White,
    primaryContainer = SlateNavyContainer,
    onPrimaryContainer = OnSlateNavyContainer,
    secondary = EmeraldSecondary,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = CobaltTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CobaltContainer,
    onTertiaryContainer = OnCobaltContainer,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val CallLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun CallLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticPalette = if (darkTheme) DarkCallTypePalette else LightCallTypePalette

    CompositionLocalProvider(LocalCallTypePalette provides semanticPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = CallLedgerShapes,
            content = content
        )
    }
}
