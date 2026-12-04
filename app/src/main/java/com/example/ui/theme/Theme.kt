package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = MintTeal,
    onPrimary = OnForestTealContainer,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = ForestTealContainer,
    secondary = CoralAccent,
    onSecondary = DeepCoralContainer,
    secondaryContainer = DeepCoralContainer,
    onSecondaryContainer = PdfCrimsonContainer,
    tertiary = BookmarkAmber,
    background = SlateNight,
    onBackground = LightInk,
    surface = SlateCard,
    onSurface = LightInk,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = MutedLightInk,
    outline = DarkOutline,
    outlineVariant = Color(0xFF282F38),
)

private val LightColorScheme = lightColorScheme(
    primary = ForestTeal,
    onPrimary = Color.White,
    primaryContainer = ForestTealContainer,
    onPrimaryContainer = OnForestTealContainer,
    secondary = PdfCrimson,
    onSecondary = Color.White,
    secondaryContainer = PdfCrimsonContainer,
    onSecondaryContainer = Color(0xFF5A180B),
    tertiary = SpdfEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SpdfEmeraldContainer,
    onTertiaryContainer = Color(0xFF073B36),
    background = Alabaster,
    onBackground = InkPrimary,
    surface = WarmPaper,
    onSurface = InkPrimary,
    surfaceVariant = SandSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerHigh = SandContainerHigh,
    outline = OutlineWarm,
    outlineVariant = Color(0xFFE6DFD3),
)

val DocDockShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun DocDockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = DocDockShapes,
        content = content,
    )
}
