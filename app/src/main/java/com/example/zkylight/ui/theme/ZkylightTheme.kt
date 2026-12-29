package com.example.zkylight.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.zkylight.model.AppThemePreset

@Immutable
data class ZkylightPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val navRail: Color,
    val navRailActive: Color,
    val primary: Color,
    val primarySoft: Color,
    val accentGold: Color,
    val accentGoldSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val danger: Color
)

private val SkylightLightPalette = ZkylightPalette(
    isDark = false,
    canvas = Color(0xFFF5F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEDF1F7),
    navRail = Color(0xFF1A2234),
    navRailActive = Color(0xFF2E3B55),
    primary = Color(0xFF0F766E),
    primarySoft = Color(0xFFE0F2F1),
    accentGold = Color(0xFFF59E0B),
    accentGoldSoft = Color(0xFFFEF3C7),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF5B6475),
    border = Color(0xFFE2E8F0),
    danger = Color(0xFFDC2626)
)

private val MidnightDarkPalette = ZkylightPalette(
    isDark = true,
    canvas = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    surfaceMuted = Color(0xFF283548),
    navRail = Color(0xFF090E1A),
    navRailActive = Color(0xFF1E293B),
    primary = Color(0xFF2DD4BF),
    primarySoft = Color(0xFF134E4A),
    accentGold = Color(0xFFFBBF24),
    accentGoldSoft = Color(0xFF422F0B),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    border = Color(0xFF334155),
    danger = Color(0xFFF87171)
)

private val WarmSandPalette = ZkylightPalette(
    isDark = false,
    canvas = Color(0xFFFAF6F0),
    surface = Color(0xFFFFFDF9),
    surfaceMuted = Color(0xFFF1E8DC),
    navRail = Color(0xFF2D221D),
    navRailActive = Color(0xFF49372F),
    primary = Color(0xFFC26D3A),
    primarySoft = Color(0xFFFBE9DD),
    accentGold = Color(0xFFD97706),
    accentGoldSoft = Color(0xFFFEF3C7),
    textPrimary = Color(0xFF291D18),
    textSecondary = Color(0xFF6B584E),
    border = Color(0xFFE6D9C9),
    danger = Color(0xFFDC2626)
)

private val NordicForestPalette = ZkylightPalette(
    isDark = false,
    canvas = Color(0xFFF2F7F4),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFE4EFE8),
    navRail = Color(0xFF142821),
    navRailActive = Color(0xFF224236),
    primary = Color(0xFF15803D),
    primarySoft = Color(0xFFDCFCE7),
    accentGold = Color(0xFFEAB308),
    accentGoldSoft = Color(0xFFFEF9C3),
    textPrimary = Color(0xFF112118),
    textSecondary = Color(0xFF4B6356),
    border = Color(0xFFD2E2D8),
    danger = Color(0xFFDC2626)
)

private val OceanBreezePalette = ZkylightPalette(
    isDark = false,
    canvas = Color(0xFFF0F7FF),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFE2EEFC),
    navRail = Color(0xFF0E253D),
    navRailActive = Color(0xFF1D3E63),
    primary = Color(0xFF2563EB),
    primarySoft = Color(0xFFDBEAFE),
    accentGold = Color(0xFFF59E0B),
    accentGoldSoft = Color(0xFFFEF3C7),
    textPrimary = Color(0xFF0F1F38),
    textSecondary = Color(0xFF4E627F),
    border = Color(0xFFCEDEF2),
    danger = Color(0xFFDC2626)
)

fun paletteFor(preset: AppThemePreset): ZkylightPalette = when (preset) {
    AppThemePreset.SKYLIGHT_LIGHT -> SkylightLightPalette
    AppThemePreset.MIDNIGHT_DARK -> MidnightDarkPalette
    AppThemePreset.WARM_SAND -> WarmSandPalette
    AppThemePreset.NORDIC_FOREST -> NordicForestPalette
    AppThemePreset.OCEAN_BREEZE -> OceanBreezePalette
}

val LocalZkylightPalette = staticCompositionLocalOf { SkylightLightPalette }

object ZkylightColors {
    val Canvas: Color @Composable get() = LocalZkylightPalette.current.canvas
    val Surface: Color @Composable get() = LocalZkylightPalette.current.surface
    val SurfaceMuted: Color @Composable get() = LocalZkylightPalette.current.surfaceMuted
    val NavRail: Color @Composable get() = LocalZkylightPalette.current.navRail
    val NavRailActive: Color @Composable get() = LocalZkylightPalette.current.navRailActive
    val Primary: Color @Composable get() = LocalZkylightPalette.current.primary
    val PrimarySoft: Color @Composable get() = LocalZkylightPalette.current.primarySoft
    val AccentGold: Color @Composable get() = LocalZkylightPalette.current.accentGold
    val AccentGoldSoft: Color @Composable get() = LocalZkylightPalette.current.accentGoldSoft
    val TextPrimary: Color @Composable get() = LocalZkylightPalette.current.textPrimary
    val TextSecondary: Color @Composable get() = LocalZkylightPalette.current.textSecondary
    val Border: Color @Composable get() = LocalZkylightPalette.current.border
    val Danger: Color @Composable get() = LocalZkylightPalette.current.danger

    // Always readable dark ink for pastel Google Keep note cards
    val KeepInkPrimary: Color = Color(0xFF111827)
    val KeepInkSecondary: Color = Color(0xFF4B5563)
}

private val ZkylightTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun ZkylightTheme(
    preset: AppThemePreset = AppThemePreset.SKYLIGHT_LIGHT,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(preset)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = Color(0xFF042F2E),
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = Color(0xFFCCFBF1),
            secondary = Color(0xFF818CF8),
            onSecondary = Color(0xFF1E1B4B),
            tertiary = palette.accentGold,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primary,
            secondary = Color(0xFF4F46E5),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0E7FF),
            onSecondaryContainer = Color(0xFF1E1B4B),
            tertiary = palette.accentGold,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalZkylightPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZkylightTypography,
            content = content
        )
    }
}
