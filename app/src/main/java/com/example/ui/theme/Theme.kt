package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VuonThuLightColorScheme = lightColorScheme(
    primary = HoneyOrange,
    onPrimary = Color.White,
    primaryContainer = HoneyOrangeContainer,
    onPrimaryContainer = Color(0xFF4E2300),
    secondary = LeafGreen,
    onSecondary = Color.White,
    secondaryContainer = LeafGreenContainer,
    onSecondaryContainer = Color(0xFF0E390B),
    tertiary = SkyBlue,
    onTertiary = Color.White,
    tertiaryContainer = SkyBlueContainer,
    onTertiaryContainer = Color(0xFF00324D),
    background = SunnyCream,
    onBackground = ForestInk,
    surface = CardWhite,
    onSurface = ForestInk,
    surfaceVariant = Color(0xFFF4F1E3),
    onSurfaceVariant = ForestMuted,
    outline = SoftBorder,
)

private val VuonThuShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(38.dp),
)

@Composable
fun VuonThuTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VuonThuLightColorScheme,
        typography = Typography,
        shapes = VuonThuShapes,
        content = content,
    )
}
