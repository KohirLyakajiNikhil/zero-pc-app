package com.zeropc.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7C9CFF),
    onPrimary = Color(0xFF07122E),
    primaryContainer = Color(0xFF22346B),
    onPrimaryContainer = Color(0xFFDDE5FF),
    secondary = Color(0xFF5ADCF2),
    onSecondary = Color(0xFF04222A),
    secondaryContainer = Color(0xFF12384A),
    onSecondaryContainer = Color(0xFFC5F2FB),
    tertiary = Color(0xFFC0A6FF),
    onTertiary = Color(0xFF1C0E45),
    tertiaryContainer = Color(0xFF3B2A78),
    onTertiaryContainer = Color(0xFFE9DEFF),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFE9EEFC),
    surface = Color(0xFF0C1322),
    onSurface = Color(0xFFE9EEFC),
    surfaceVariant = Color(0xFF151F35),
    onSurfaceVariant = Color(0xFF9EACCB),
    outline = Color(0xFF33415F),
    outlineVariant = Color(0xFF1F2B45),
    error = Color(0xFFF87171),
    onError = Color(0xFF3B0808),
    errorContainer = Color(0xFF4A1717),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE9EEFC),
    inverseOnSurface = Color(0xFF111A2E),
    inversePrimary = Color(0xFF3D5CCC),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3D5CCC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE4FF),
    onPrimaryContainer = Color(0xFF0B1B4D),
    secondary = Color(0xFF0E7E96),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC8F1FA),
    onSecondaryContainer = Color(0xFF04222A),
    tertiary = Color(0xFF6D4FD1),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9DEFF),
    onTertiaryContainer = Color(0xFF1C0E45),
    background = Color(0xFFF5F7FE),
    onBackground = Color(0xFF0D1428),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D1428),
    surfaceVariant = Color(0xFFE9EDF9),
    onSurfaceVariant = Color(0xFF54617F),
    outline = Color(0xFFB9C3DB),
    outlineVariant = Color(0xFFDCE2F0),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF111A2E),
    inverseOnSurface = Color(0xFFE9EEFC),
    inversePrimary = Color(0xFF7C9CFF),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ZeroPcTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
