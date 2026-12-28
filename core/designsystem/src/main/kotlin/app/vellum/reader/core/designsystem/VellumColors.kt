package app.vellum.reader.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.vellum.reader.core.model.AccentPalette
import app.vellum.reader.core.model.AppThemeMode

/**
 * Complete semantic color tokens for Vellum.
 * Composables must read colors from [VellumTheme.colors] instead of hardcoding hex values.
 */
@Immutable
data class VellumColorPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val disabled: Color,
    val divider: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val LocalVellumColors = staticCompositionLocalOf {
    buildVellumPalette(
        themeMode = AppThemeMode.WARM_PAPER,
        accentPalette = AccentPalette.TERRACOTTA,
        systemDark = false,
    )
}

fun buildVellumPalette(
    themeMode: AppThemeMode,
    accentPalette: AccentPalette,
    systemDark: Boolean,
): VellumColorPalette {
    val effective = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) AppThemeMode.DARK else AppThemeMode.WARM_PAPER
        else -> themeMode
    }

    val isDark = effective == AppThemeMode.DARK || effective == AppThemeMode.AMOLED
    val accentLight = Color(accentPalette.primaryHex)
    val accentDark = when (accentPalette) {
        AccentPalette.TERRACOTTA -> Color(0xFFD98066)
        AccentPalette.FOREST -> Color(0xFF7CB093)
        AccentPalette.INK -> Color(0xFF8AA8CE)
        AccentPalette.OCHRE -> Color(0xFFD4A85E)
        AccentPalette.PLUM -> Color(0xFFC48FA9)
    }
    val secondaryLight = Color(accentPalette.secondaryHex)
    val accent = if (isDark) accentDark else accentLight

    return when (effective) {
        AppThemeMode.LIGHT -> VellumColorPalette(
            background = Color(0xFFFAF9F7),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFF3F1EC),
            surfaceVariant = Color(0xFFECE9E2),
            primary = accent,
            onPrimary = Color(0xFFFFFFFF),
            secondary = secondaryLight,
            accent = accent,
            accentContainer = accent.copy(alpha = 0.12f),
            onAccentContainer = accent,
            textPrimary = Color(0xFF1A1815),
            textSecondary = Color(0xFF5F5951),
            textTertiary = Color(0xFF8A8379),
            disabled = Color(0xFFB5AFA6),
            divider = Color(0xFFE5E0D8),
            success = Color(0xFF2E6B4E),
            warning = Color(0xFF9A6619),
            error = Color(0xFFA83A32),
            scrim = Color(0x661A1815),
            isDark = false,
        )

        AppThemeMode.WARM_PAPER, AppThemeMode.SYSTEM -> VellumColorPalette(
            background = Color(0xFFF6F1E7),
            surface = Color(0xFFFBF8F2),
            surfaceElevated = Color(0xFFEEE7DA),
            surfaceVariant = Color(0xFFE5DDD0),
            primary = accent,
            onPrimary = Color(0xFFFFFFFF),
            secondary = secondaryLight,
            accent = accent,
            accentContainer = accent.copy(alpha = 0.13f),
            onAccentContainer = accent,
            textPrimary = Color(0xFF231F1A),
            textSecondary = Color(0xFF665D51),
            textTertiary = Color(0xFF8D8273),
            disabled = Color(0xFFB7ADA0),
            divider = Color(0xFFDCD3C4),
            success = Color(0xFF33664A),
            warning = Color(0xFF946118),
            error = Color(0xFFA43C33),
            scrim = Color(0x6B231F1A),
            isDark = false,
        )

        AppThemeMode.SEPIA -> VellumColorPalette(
            background = Color(0xFFEDE0C8),
            surface = Color(0xFFF4EAD6),
            surfaceElevated = Color(0xFFE3D3B5),
            surfaceVariant = Color(0xFFDCC9A7),
            primary = accent,
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF6E5336),
            accent = accent,
            accentContainer = accent.copy(alpha = 0.15f),
            onAccentContainer = Color(0xFF5D2A1C),
            textPrimary = Color(0xFF2F2316),
            textSecondary = Color(0xFF6A553B),
            textTertiary = Color(0xFF8A7253),
            disabled = Color(0xFFB29F82),
            divider = Color(0xFFD3BE9B),
            success = Color(0xFF355E3D),
            warning = Color(0xFF8A5614),
            error = Color(0xFF9A3529),
            scrim = Color(0x732F2316),
            isDark = false,
        )

        AppThemeMode.DARK -> VellumColorPalette(
            background = Color(0xFF171614),
            surface = Color(0xFF211F1C),
            surfaceElevated = Color(0xFF2B2824),
            surfaceVariant = Color(0xFF34312C),
            primary = accent,
            onPrimary = Color(0xFF171614),
            secondary = Color(0xFFB5ACA0),
            accent = accent,
            accentContainer = accent.copy(alpha = 0.18f),
            onAccentContainer = accent,
            textPrimary = Color(0xFFE7E1D7),
            textSecondary = Color(0xFFA39B8F),
            textTertiary = Color(0xFF7D766B),
            disabled = Color(0xFF57524A),
            divider = Color(0xFF322E29),
            success = Color(0xFF75B08B),
            warning = Color(0xFFD6A358),
            error = Color(0xFFDC7870),
            scrim = Color(0xA6000000),
            isDark = true,
        )

        AppThemeMode.AMOLED -> VellumColorPalette(
            background = Color(0xFF000000),
            surface = Color(0xFF100F0E),
            surfaceElevated = Color(0xFF1A1917),
            surfaceVariant = Color(0xFF24221F),
            primary = accent,
            onPrimary = Color(0xFF000000),
            secondary = Color(0xFFA8A094),
            accent = accent,
            accentContainer = accent.copy(alpha = 0.20f),
            onAccentContainer = accent,
            textPrimary = Color(0xFFDCD6CC),
            textSecondary = Color(0xFF968E83),
            textTertiary = Color(0xFF6E675E),
            disabled = Color(0xFF47433D),
            divider = Color(0xFF23211E),
            success = Color(0xFF6EA884),
            warning = Color(0xFFCC9B52),
            error = Color(0xFFD47068),
            scrim = Color(0xBF000000),
            isDark = true,
        )
    }
}

/**
 * Curated heritage clothbound cover palettes used for books without embedded artwork.
 */
object ClothCoverPalettes {
    val swatches = listOf(
        Color(0xFF3C4C42) to Color(0xFFEAE3D2), // Deep Sage
        Color(0xFF6E3B33) to Color(0xFFF1E6D6), // Oxblood
        Color(0xFF2F3E52) to Color(0xFFEAE4D8), // Prussian Blue
        Color(0xFF7B5B34) to Color(0xFFF5ECD9), // Umber Ochre
        Color(0xFF4E3D4B) to Color(0xFFEDE4DC), // Heather Plum
        Color(0xFF3B4F4F) to Color(0xFFE8E4D8), // Slate Teal
        Color(0xFF5A4E3C) to Color(0xFFF0E8D7), // Raw Walnut
        Color(0xFF2E2A27) to Color(0xFFE6DEC9), // Charcoal Linen
    )
}
