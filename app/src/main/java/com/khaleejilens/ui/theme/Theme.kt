package com.khaleejilens.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khaleejilens.data.settings.ThemeMode

@Immutable
data class LensPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val border: Color,
    val warning: Color,
    val danger: Color,
    val success: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val LightLensPalette = LensPalette(
    background = Color(0xFFFBF8F2),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF4EFE4),
    surfaceHigh = Color(0xFFEDE5D5),
    text = Color(0xFF101917),
    textMuted = Color(0xFF586A62),
    accent = Color(0xFF0C7A5D),
    accentDeep = Color(0xFF075440),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFDFF2E9),
    border = Color(0xFFE2D9C7),
    warning = Color(0xFF9A5A08),
    danger = Color(0xFFB3261E),
    success = Color(0xFF0C7A5D),
    scrim = Color(0x99000806),
    isDark = false,
)

val DarkLensPalette = LensPalette(
    background = Color(0xFF0A100E),
    surface = Color(0xFF111A17),
    surfaceAlt = Color(0xFF17221E),
    surfaceHigh = Color(0xFF1E2B26),
    text = Color(0xFFF1EFE7),
    textMuted = Color(0xFF9BAAA2),
    accent = Color(0xFF4BD9A6),
    accentDeep = Color(0xFF2FB584),
    onAccent = Color(0xFF04231A),
    accentSoft = Color(0xFF133128),
    border = Color(0xFF26352F),
    warning = Color(0xFFF0A15A),
    danger = Color(0xFFFF8A80),
    success = Color(0xFF4BD9A6),
    scrim = Color(0xB3000806),
    isDark = true,
)

val LocalLensPalette = staticCompositionLocalOf { LightLensPalette }

object LensTheme {
    val palette: LensPalette
        @Composable get() = LocalLensPalette.current
}

private val lensTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp),
)

@Composable
fun KhaleejiTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkLensPalette else LightLensPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.text,
            secondary = palette.accentDeep,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White,
            scrim = palette.scrim,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.accentDeep,
            secondary = palette.accentDeep,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White,
            scrim = palette.scrim,
        )
    }
    CompositionLocalProvider(LocalLensPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = lensTypography,
            shapes = androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
            ),
            content = content,
        )
    }
}

/** Arabic needs a taller line box than Latin at the same size to sit correctly in Compose. */
fun arabicStyle(size: Int = 28, weight: FontWeight = FontWeight.Medium): TextStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.7f).sp,
)
