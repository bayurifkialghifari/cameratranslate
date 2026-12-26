package com.karuhundeveloper.cameratranslate.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class TranslatePalette(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentText: Color,
    val accentSoft: Color,
    val accentPressed: Color,
    val onAccent: Color,
    val border: Color,
    val divider: Color,
    val warningBackground: Color,
    val warningText: Color,
    val success: Color,
    val successSoft: Color,
    val error: Color,
)

// Anti-slop industrial camera palette (zero SaaS blue):
// Matte warm stone paper / deep obsidian carbon paired with Acid Volt (#C8F135) & dark ink.
val LightTranslatePalette = TranslatePalette(
    background = Color(0xFFF4F4F0),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFE7E7E0),
    text = Color(0xFF101114),
    muted = Color(0xFF5F6268),
    accent = Color(0xFFC8F135),
    accentText = Color(0xFF476400),
    accentSoft = Color(0xFFEEF7C8),
    accentPressed = Color(0xFFB4DF20),
    onAccent = Color(0xFF101114),
    border = Color(0x16101114),
    divider = Color(0x12101114),
    warningBackground = Color(0xFFFBF2DF),
    warningText = Color(0xFF8A5300),
    success = Color(0xFF1B7A4B),
    successSoft = Color(0xFFE4F4EC),
    error = Color(0xFFB82E2E),
)

val DarkTranslatePalette = TranslatePalette(
    background = Color(0xFF0B0C0E),
    surface = Color(0xFF141619),
    surfaceMuted = Color(0xFF1E2025),
    text = Color(0xFFF4F4F0),
    muted = Color(0xFF93969E),
    accent = Color(0xFFC8F135),
    accentText = Color(0xFFC8F135),
    accentSoft = Color(0xFF1E260C),
    accentPressed = Color(0xFFB4DF20),
    onAccent = Color(0xFF0E1012),
    border = Color(0x22FFFFFF),
    divider = Color(0x18FFFFFF),
    warningBackground = Color(0xFF2A2112),
    warningText = Color(0xFFF5BE69),
    success = Color(0xFF4CD994),
    successSoft = Color(0xFF12261C),
    error = Color(0xFFF06464),
)

val LocalTranslatePalette = staticCompositionLocalOf { LightTranslatePalette }

object TranslateTheme {
    val palette: TranslatePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalTranslatePalette.current
}

val TranslateTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun CameraTranslateTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) DarkTranslatePalette else LightTranslatePalette

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.muted,
            outline = palette.muted,
            error = palette.error,
        )
    } else {
        lightColorScheme(
            primary = palette.accentText,
            onPrimary = Color.White,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.muted,
            outline = palette.muted,
            error = palette.error,
        )
    }

    CompositionLocalProvider(LocalTranslatePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TranslateTypography,
            content = content,
        )
    }
}
