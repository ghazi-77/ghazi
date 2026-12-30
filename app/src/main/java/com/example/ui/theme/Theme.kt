package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = StudioTeal,
    onPrimary = Color.White,
    primaryContainer = StudioTealContainer,
    onPrimaryContainer = StudioTealOnContainer,
    secondary = AcademicNavy,
    onSecondary = Color.White,
    secondaryContainer = SlateVariantLight,
    onSecondaryContainer = AcademicNavy,
    tertiary = EditorialAmber,
    onTertiary = Color.White,
    tertiaryContainer = EditorialAmberContainer,
    onTertiaryContainer = EditorialAmberOnContainer,
    background = SlateSurfaceLight,
    onBackground = InkPrimaryLight,
    surface = SlateCardLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SlateVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = SlateBorderLight,
    error = SignalRed,
    errorContainer = SignalRedContainer
)

private val DarkColors = darkColorScheme(
    primary = StudioTealBright,
    onPrimary = AcademicNavyDark,
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Color(0xFF93C5FD),
    onSecondary = AcademicNavyDark,
    secondaryContainer = SlateVariantDark,
    onSecondaryContainer = InkPrimaryDark,
    tertiary = EditorialAmberBright,
    onTertiary = AcademicNavyDark,
    tertiaryContainer = Color(0xFF451A03),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = SlateSurfaceDark,
    onBackground = InkPrimaryDark,
    surface = SlateCardDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SlateVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = SlateBorderDark,
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF450A0A)
)

private val LectureMindShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LectureMindTheme(
    darkTheme: Boolean = false,
    isRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = LectureMindTypography,
            shapes = LectureMindShapes,
            content = content
        )
    }
}
