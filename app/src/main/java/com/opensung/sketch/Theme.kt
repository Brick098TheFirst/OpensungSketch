package com.opensung.sketch

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SketchLight = lightColorScheme(
    primary = Color(0xFF3E4FD8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF06136B),
    secondary = Color(0xFF5B5D72),
    secondaryContainer = Color(0xFFE0E1F9),
    onSecondaryContainer = Color(0xFF181A2C),
    tertiary = Color(0xFF76546E),
    tertiaryContainer = Color(0xFFFFD7F1),
    onTertiaryContainer = Color(0xFF2D1228),
    background = Color(0xFFF8F8FD),
    onBackground = Color(0xFF1A1B21),
    surface = Color(0xFFF8F8FD),
    onSurface = Color(0xFF1A1B21),
    surfaceVariant = Color(0xFFE2E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFC7C5D0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F2F9),
    surfaceContainer = Color(0xFFECECF4),
    surfaceContainerHigh = Color(0xFFE6E6EE),
    surfaceContainerHighest = Color(0xFFE0E0E8),
)

private val SketchDark = darkColorScheme(
    primary = Color(0xFFBBC3FF),
    onPrimary = Color(0xFF06208C),
    primaryContainer = Color(0xFF2639BA),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFC4C5DD),
    secondaryContainer = Color(0xFF434659),
    onSecondaryContainer = Color(0xFFE0E1F9),
    tertiary = Color(0xFFE5BAD7),
    tertiaryContainer = Color(0xFF5C3F55),
    onTertiaryContainer = Color(0xFFFFD7F1),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE4E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE4E1E9),
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = Color(0xFFC7C5D0),
    outline = Color(0xFF918F9A),
    outlineVariant = Color(0xFF46464F),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF282A30),
    surfaceContainerHighest = Color(0xFF33343B),
)

private fun TextStyle.strong(weight: FontWeight = FontWeight.SemiBold, tracking: Float = 0f) =
    copy(fontWeight = weight, letterSpacing = tracking.sp)

private val BaseTypography = Typography()

private val SketchTypography = Typography(
    headlineLarge = BaseTypography.headlineLarge.strong(FontWeight.Bold, -0.5f),
    headlineMedium = BaseTypography.headlineMedium.strong(FontWeight.Bold, -0.4f),
    headlineSmall = BaseTypography.headlineSmall.strong(FontWeight.SemiBold, -0.2f),
    titleLarge = BaseTypography.titleLarge.strong(FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.strong(FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.strong(FontWeight.Medium),
    bodyLarge = BaseTypography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = BaseTypography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = BaseTypography.labelLarge.strong(FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.strong(FontWeight.Medium),
    labelSmall = BaseTypography.labelSmall.strong(FontWeight.Medium),
)

private val SketchShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun OpensungSketchTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> SketchDark
        else -> SketchLight
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = SketchTypography,
        shapes = SketchShapes,
        content = content,
    )
}
