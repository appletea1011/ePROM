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
    onSecondary = Color.White,
    secondaryContainer = HospitalBrand.ChipBg,
    onSecondaryContainer = HospitalBrand.ChipText,
    tertiary = HospitalBrand.Sky,
    onTertiary = Color.White,
    background = HospitalBrand.SurfaceCanvas,
    onBackground = HospitalBrand.TextStrong,
    surface = HospitalBrand.SurfaceCard,
    onSurface = HospitalBrand.TextStrong,
    surfaceVariant = HospitalBrand.SurfaceCanvas,
    onSurfaceVariant = HospitalBrand.TextMuted,
    outline = HospitalBrand.OutlineControl,
    outlineVariant = HospitalBrand.OutlineSoft,
    error = HospitalBrand.Danger,
    onError = Color.White,
    errorContainer = HospitalBrand.DangerBg,
    onErrorContainer = HospitalBrand.Danger,
    // 확인창·메뉴·날짜 선택의 기본 보라 기운을 없애고 흰 바탕으로(2026-10-07).
    surfaceTint = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = HospitalBrand.SurfaceCanvas
)

/** 2026-10-06 디자인: 작은 칩 10, 버튼·선택지 14, 카드 20, 확인창 28. */
private val PostOpShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
