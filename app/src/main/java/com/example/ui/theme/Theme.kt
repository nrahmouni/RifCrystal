package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PhonolithDarkColorScheme = darkColorScheme(
    primary = AmethystGlow,
    onPrimary = ObsidianVoid,
    primaryContainer = AmethystContainer,
    onPrimaryContainer = AmethystSoft,
    secondary = CopperGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = CopperContainer,
    onSecondaryContainer = CopperGold,
    tertiary = AmethystSoft,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmethystContainer,
    onTertiaryContainer = AmethystSoft,
    background = ObsidianVoid,
    onBackground = QuartzIvory,
    surface = BasaltSurface,
    onSurface = QuartzIvory,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = FeldsparSilver,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = BasaltSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = MineralGlass,
    surfaceContainerHighest = HairlineOutline,
    outline = HairlineOutline,
    outlineVariant = SubtleOutline,
    error = CinnabarVermilion,
    onError = ObsidianVoid
)

val PhonolithShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun PhonolithTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PhonolithDarkColorScheme,
        typography = PhonolithTypography,
        shapes = PhonolithShapes,
        content = content
    )
}
