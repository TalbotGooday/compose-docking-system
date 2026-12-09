package com.fivesky.docking.sample

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Graphite neutrals + one emerald accent. Dark is built on its own, not inverted from light.
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CC38A),
    onPrimary = Color(0xFF05271A),
    primaryContainer = Color(0xFF1B3A2C),
    onPrimaryContainer = Color(0xFFB6F0D3),
    background = Color(0xFF15171A),
    onBackground = Color(0xFFE2E4E8),
    surface = Color(0xFF15171A),
    onSurface = Color(0xFFE2E4E8),
    onSurfaceVariant = Color(0xFF9AA0A9),
    surfaceContainerLowest = Color(0xFF111316),
    surfaceContainerLow = Color(0xFF1A1D21),
    surfaceContainer = Color(0xFF1F2227),
    surfaceContainerHigh = Color(0xFF25292F),
    surfaceContainerHighest = Color(0xFF2C3037),
    outline = Color(0xFF4A5059),
    outlineVariant = Color(0xFF2B2F35),
    error = Color(0xFFF2777A),
    inverseSurface = Color(0xFFE2E4E8),
    inverseOnSurface = Color(0xFF1F2227),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF167A4D),
    onPrimary = Color(0xFFF7FBF8),
    primaryContainer = Color(0xFFCDEEDC),
    onPrimaryContainer = Color(0xFF0B3321),
    background = Color(0xFFF6F7F8),
    onBackground = Color(0xFF1B1D21),
    surface = Color(0xFFF6F7F8),
    onSurface = Color(0xFF1B1D21),
    onSurfaceVariant = Color(0xFF5B616A),
    surfaceContainerLowest = Color(0xFFFDFDFD),
    surfaceContainerLow = Color(0xFFF0F1F3),
    surfaceContainer = Color(0xFFEAECEE),
    surfaceContainerHigh = Color(0xFFE3E5E8),
    surfaceContainerHighest = Color(0xFFDCDFE3),
    outline = Color(0xFF8C929B),
    outlineVariant = Color(0xFFD3D6DB),
    error = Color(0xFFB3261E),
    inverseSurface = Color(0xFF2C3037),
    inverseOnSurface = Color(0xFFE2E4E8),
)

/** Syntax and diff roles: content colors the Material scheme has no slots for. */
@Immutable
data class CodeColors(
    val keyword: Color,
    val string: Color,
    val number: Color,
    val type: Color,
    val comment: Color,
    val added: Color,
    val removed: Color,
    val warning: Color,
)

private val DarkCode = CodeColors(
    keyword = Color(0xFFE3A869),
    string = Color(0xFF9CCB7A),
    number = Color(0xFF7FB4E0),
    type = Color(0xFF7DD3C0),
    comment = Color(0xFF7A828C),
    added = Color(0xFF4CC38A),
    removed = Color(0xFFF2777A),
    warning = Color(0xFFE3B341),
)

private val LightCode = CodeColors(
    keyword = Color(0xFF9A4D00),
    string = Color(0xFF3B7A1E),
    number = Color(0xFF1F5FA8),
    type = Color(0xFF00786A),
    comment = Color(0xFF6A717B),
    added = Color(0xFF167A4D),
    removed = Color(0xFFB3261E),
    warning = Color(0xFF8A6100),
)

val LocalCodeColors = staticCompositionLocalOf { DarkCode }

val MonoFamily = FontFamily.Monospace

// Desktop density: one step tighter than the Material defaults.
private val DenseTypography = Typography().run {
    copy(
        titleSmall = titleSmall.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
        bodySmall = bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        labelMedium = labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
    )
}

// One radius scale: 4 for inputs and chips, 6 for rows, 10 for containers.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
)

@Composable
fun SampleTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors: ColorScheme = if (dark) DarkColors else LightColors
    CompositionLocalProvider(LocalCodeColors provides if (dark) DarkCode else LightCode) {
        MaterialTheme(colorScheme = colors, typography = DenseTypography, shapes = AppShapes, content = content)
    }
}
