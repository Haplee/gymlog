package com.franvi.gymlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.ThemeMode

@Immutable
data class AstryxTokens(
    val glass1: Color,
    val glass2: Color,
    val glass3: Color,
    val border: Color,
    val borderStrong: Color,
    val mutedText: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val accentHighlight: Color,
    val prAccent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardio: Color,
    val cardioContainer: Color,
    val hairline: Color,
    val isDark: Boolean
)

val LocalGymLogColors = staticCompositionLocalOf {
    AstryxTokens(
        glass1 = CharcoalSurface1,
        glass2 = CharcoalSurface2,
        glass3 = CharcoalSurface3,
        border = CharcoalBorder,
        borderStrong = CharcoalBorderStrong,
        mutedText = SlateInkMuted,
        accentSoft = EmeraldMuted,
        accentBorder = EmeraldBorder,
        accentHighlight = EmeraldBright,
        prAccent = ElectricLimePr,
        success = StatusSuccess,
        successContainer = StatusSuccessBg,
        warning = StatusWarning,
        warningContainer = StatusWarningBg,
        cardio = StatusInfo,
        cardioContainer = StatusInfoBg,
        hairline = CharcoalBorder,
        isDark = true
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnDark,
    primaryContainer = EmeraldMuted,
    onPrimaryContainer = EmeraldBright,
    secondary = StatusInfo,
    onSecondary = CharcoalCanvas,
    secondaryContainer = StatusInfoBg,
    onSecondaryContainer = StatusInfo,
    tertiary = ElectricLimePr,
    onTertiary = CharcoalCanvas,
    tertiaryContainer = Color(0x22A3E635),
    onTertiaryContainer = ElectricLimePr,
    background = CharcoalCanvas,
    onBackground = SlateInkPrimary,
    surface = CharcoalSurface1,
    onSurface = SlateInkPrimary,
    surfaceVariant = CharcoalSurface2,
    onSurfaceVariant = SlateInkSecondary,
    surfaceContainerLowest = CharcoalDepth,
    surfaceContainerLow = CharcoalSurface1,
    surfaceContainer = CharcoalSurface2,
    surfaceContainerHigh = CharcoalSurface3,
    surfaceContainerHighest = Color(0xFF2B353F),
    outline = CharcoalBorder,
    outlineVariant = CharcoalBorderStrong,
    error = StatusDanger,
    onError = CharcoalCanvas,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = EmeraldOnLight,
    primaryContainer = EmeraldSoftLight,
    onPrimaryContainer = Color(0xFF065F46),
    secondary = InfoLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = ElectricLimeLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFECFCCB),
    onTertiaryContainer = Color(0xFF3F6212),
    background = LightCanvas,
    onBackground = LightInkPrimary,
    surface = LightSurface1,
    onSurface = LightInkPrimary,
    surfaceVariant = LightSurface2,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = LightSurface1,
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightSurface2,
    surfaceContainerHigh = LightSurface3,
    surfaceContainerHighest = Color(0xFFD1DBD8),
    outline = LightBorder,
    outlineVariant = LightBorderStrong,
    error = DangerLight,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = DangerLight
)

val GymLogShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

fun accentColorPreview(palette: AccentPalette): Color = Color(palette.darkHex)

@Composable
fun GymLogTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.EMERALD,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val reducedMotion = rememberSystemReducedMotion()
    val darkPrimary = Color(accentPalette.darkHex)
    val darkHighlight = Color(accentPalette.brightHex)
    val lightPrimary = Color(accentPalette.lightHex)

    val colors = if (useDark) {
        DarkColorScheme.copy(
            primary = darkPrimary,
            onPrimary = if (accentPalette.darkInkLight) Color.White else Color(0xFF041410),
            primaryContainer = darkPrimary.copy(alpha = 0.16f),
            onPrimaryContainer = darkHighlight
        )
    } else {
        LightColorScheme.copy(
            primary = lightPrimary,
            onPrimary = Color.White,
            primaryContainer = lightPrimary.copy(alpha = 0.13f),
            onPrimaryContainer = lightPrimary
        )
    }

    val tokens = if (useDark) {
        AstryxTokens(
            glass1 = CharcoalSurface1,
            glass2 = CharcoalSurface2,
            glass3 = CharcoalSurface3,
            border = CharcoalBorder,
            borderStrong = CharcoalBorderStrong,
            mutedText = SlateInkMuted,
            accentSoft = darkPrimary.copy(alpha = 0.16f),
            accentBorder = darkPrimary.copy(alpha = 0.34f),
            accentHighlight = darkHighlight,
            prAccent = ElectricLimePr,
            success = StatusSuccess,
            successContainer = StatusSuccessBg,
            warning = StatusWarning,
            warningContainer = StatusWarningBg,
            cardio = StatusInfo,
            cardioContainer = StatusInfoBg,
            hairline = CharcoalBorder,
            isDark = true
        )
    } else {
        AstryxTokens(
            glass1 = LightSurface1,
            glass2 = LightSurface2,
            glass3 = LightSurface3,
            border = LightBorder,
            borderStrong = LightBorderStrong,
            mutedText = LightInkMuted,
            accentSoft = lightPrimary.copy(alpha = 0.12f),
            accentBorder = lightPrimary.copy(alpha = 0.30f),
            accentHighlight = darkPrimary,
            prAccent = ElectricLimeLight,
            success = Color(0xFF047857),
            successContainer = Color(0xFFD1FAE5),
            warning = Color(0xFF92400E),
            warningContainer = Color(0xFFFEF3C7),
            cardio = Color(0xFF0369A1),
            cardioContainer = Color(0xFFE0F2FE),
            hairline = LightBorder,
            isDark = false
        )
    }

    CompositionLocalProvider(
        LocalGymLogColors provides tokens,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = GymLogTypography,
            shapes = GymLogShapes,
            content = content
        )
    }
}

