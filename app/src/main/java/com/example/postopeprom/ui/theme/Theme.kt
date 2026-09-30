package com.example.postopeprom.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val LightHospitalScheme = lightColorScheme(
    primary = HospitalBrand.Blue,
    onPrimary = Color.White,
    primaryContainer = HospitalBrand.SkyPale,
    onPrimaryContainer = HospitalBrand.Blue,
    secondary = HospitalBrand.Sky,
    onSecondary = HospitalBrand.Blue,
    secondaryContainer = Color(0xFFD6EBFA),
    onSecondaryContainer = HospitalBrand.Blue,
    tertiary = HospitalBrand.Sky,
    onTertiary = HospitalBrand.Blue,
    background = HospitalBrand.SurfaceCanvas,
    onBackground = HospitalBrand.Blue,
    surface = HospitalBrand.SurfaceCard,
    onSurface = Color(0xFF101B33),
    surfaceVariant = Color(0xFFDCEAF6),
    onSurfaceVariant = HospitalBrand.TextMuted,
    outline = HospitalBrand.OutlineControl,
    outlineVariant = Color(0xFFC5DDF0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val PostOpShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun PostOpTheme(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density = density.density, fontScale = 1f)
    ) {
        MaterialTheme(
            colorScheme = LightHospitalScheme,
            typography = PostOpTypography,
            shapes = PostOpShapes,
            content = content
        )
    }
}
