package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorSlateHigh = androidx.compose.ui.graphics.Color(0xFF192642)
private val ColorSlateHighest = androidx.compose.ui.graphics.Color(0xFF213152)

private val AuraDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnAccentDark,
    primaryContainer = CyanGlowSoft,
    onPrimaryContainer = TextPrimary,
    secondary = AuroraCobalt,
    onSecondary = TextPrimary,
    secondaryContainer = SlateGlassBase,
    onSecondaryContainer = TextPrimary,
    tertiary = OrchidViolet,
    onTertiary = OnAccentDark,
    tertiaryContainer = VioletGlowSoft,
    onTertiaryContainer = TextPrimary,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepMidnight,
    onSurface = TextPrimary,
    surfaceVariant = SlateGlassBase,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = DeepMidnight,
    surfaceContainer = SlateGlassBase,
    surfaceContainerHigh = ColorSlateHigh,
    surfaceContainerHighest = ColorSlateHighest,
    outline = GlassBorderSoft,
    outlineVariant = GlassBorderSoft,
    error = AlertRose,
    onError = OnAccentDark,
    errorContainer = RoseSoft,
    onErrorContainer = TextPrimary
)

val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun AuraSyncTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkColorScheme,
        typography = AuraTypography,
        shapes = AuraShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    AuraSyncTheme(content = content)
}
