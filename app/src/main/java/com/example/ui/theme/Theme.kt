package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AuroraPalette(
    val isDark: Boolean,
    val accent: Color,
    val accentGlow: Color,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassBg: Color,
    val glassBorder: Color,
    val surfaceElevated: Color,
    val omniboxBg: Color,
    val tabGridBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val syntaxTag: Color,
    val syntaxAttr: Color,
    val syntaxValue: Color,
    val syntaxComment: Color,
    val syntaxDoctype: Color,
    val syntaxText: Color,
    val statusOnline: Color = StatusOnlineGreen,
    val statusOffline: Color = StatusOfflineAmber,
    val danger: Color = DangerRose
)

private val DefaultLightChrome = AuroraPalette(
    isDark = false,
    accent = ChromeLightAccentBlue,
    accentGlow = ChromeLightAccentBlue.copy(alpha = 0.22f),
    bgTop = ChromeLightBg,
    bgMid = ChromeLightBg,
    bgBottom = ChromeLightBg,
    glassBg = ChromeLightSurfaceElevated,
    glassBorder = ChromeLightBorder,
    surfaceElevated = ChromeLightSurface,
    omniboxBg = ChromeLightOmnibox,
    tabGridBg = ChromeLightTabGridBg,
    textPrimary = ChromeLightTextPrimary,
    textSecondary = ChromeLightTextSecondary,
    orbSecondary = GoogleBlue,
    orbTertiary = GoogleGreen,
    syntaxTag = SyntaxTagLight,
    syntaxAttr = SyntaxAttrLight,
    syntaxValue = SyntaxValueLight,
    syntaxComment = SyntaxCommentLight,
    syntaxDoctype = SyntaxDoctypeLight,
    syntaxText = SyntaxTextLight
)

val LocalAuroraPalette = staticCompositionLocalOf { DefaultLightChrome }

private val ChromeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AuroraBrowserTheme(
    darkTheme: Boolean = false,
    accentColor: Color = ChromeLightAccentBlue,
    content: @Composable () -> Unit
) {
    val effectiveAccent = if (darkTheme && accentColor == ChromeLightAccentBlue) {
        ChromeDarkAccentBlue
    } else {
        accentColor
    }

    val palette = if (darkTheme) {
        AuroraPalette(
            isDark = true,
            accent = effectiveAccent,
            accentGlow = effectiveAccent.copy(alpha = 0.30f),
            bgTop = ChromeDarkBg,
            bgMid = ChromeDarkBg,
            bgBottom = ChromeDarkBg,
            glassBg = ChromeDarkSurfaceElevated,
            glassBorder = ChromeDarkBorder,
            surfaceElevated = ChromeDarkSurface,
            omniboxBg = ChromeDarkOmnibox,
            tabGridBg = ChromeDarkTabGridBg,
            textPrimary = ChromeDarkTextPrimary,
            textSecondary = ChromeDarkTextSecondary,
            orbSecondary = ChromeDarkAccentBlue,
            orbTertiary = GoogleGreen,
            syntaxTag = SyntaxTagDark,
            syntaxAttr = SyntaxAttrDark,
            syntaxValue = SyntaxValueDark,
            syntaxComment = SyntaxCommentDark,
            syntaxDoctype = SyntaxDoctypeDark,
            syntaxText = SyntaxTextDark
        )
    } else {
        DefaultLightChrome.copy(
            accent = effectiveAccent,
            accentGlow = effectiveAccent.copy(alpha = 0.22f)
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = effectiveAccent,
            onPrimary = Color(0xFF202124),
            primaryContainer = effectiveAccent.copy(alpha = 0.22f),
            onPrimaryContainer = ChromeDarkTextPrimary,
            secondary = GoogleBlue,
            onSecondary = Color.White,
            tertiary = GoogleGreen,
            background = ChromeDarkBg,
            onBackground = ChromeDarkTextPrimary,
            surface = ChromeDarkToolbar,
            onSurface = ChromeDarkTextPrimary,
            surfaceVariant = ChromeDarkSurface,
            onSurfaceVariant = ChromeDarkTextSecondary,
            outline = ChromeDarkBorder,
            error = DangerRose
        )
    } else {
        lightColorScheme(
            primary = effectiveAccent,
            onPrimary = Color.White,
            primaryContainer = effectiveAccent.copy(alpha = 0.14f),
            onPrimaryContainer = effectiveAccent,
            secondary = GoogleBlue,
            onSecondary = Color.White,
            tertiary = GoogleGreen,
            background = ChromeLightBg,
            onBackground = ChromeLightTextPrimary,
            surface = ChromeLightToolbar,
            onSurface = ChromeLightTextPrimary,
            surfaceVariant = ChromeLightSurface,
            onSurfaceVariant = ChromeLightTextSecondary,
            outline = ChromeLightBorder,
            error = DangerRose
        )
    }

    CompositionLocalProvider(LocalAuroraPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ChromeShapes,
            content = content
        )
    }
}
