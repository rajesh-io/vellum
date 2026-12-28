package app.vellum.reader.core.designsystem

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vellum.reader.core.model.AccentPalette
import app.vellum.reader.core.model.AppThemeMode

val LocalReducedMotion = staticCompositionLocalOf { false }

private val VellumShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

object VellumTheme {
    val colors: VellumColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalVellumColors.current

    val typography: VellumTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalVellumTypography.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

@Composable
fun VellumTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.TERRACOTTA,
    useDynamicColor: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val basePalette = buildVellumPalette(themeMode, accentPalette, systemDark)
    val context = LocalContext.current

    val useDyn = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val materialScheme = when {
        useDyn && basePalette.isDark -> dynamicDarkColorScheme(context)
        useDyn && !basePalette.isDark -> dynamicLightColorScheme(context)
        basePalette.isDark -> darkColorScheme(
            primary = basePalette.primary,
            onPrimary = basePalette.onPrimary,
            secondary = basePalette.secondary,
            background = basePalette.background,
            onBackground = basePalette.textPrimary,
            surface = basePalette.surface,
            onSurface = basePalette.textPrimary,
            surfaceVariant = basePalette.surfaceVariant,
            onSurfaceVariant = basePalette.textSecondary,
            outline = basePalette.divider,
            error = basePalette.error,
        )
        else -> lightColorScheme(
            primary = basePalette.primary,
            onPrimary = basePalette.onPrimary,
            secondary = basePalette.secondary,
            background = basePalette.background,
            onBackground = basePalette.textPrimary,
            surface = basePalette.surface,
            onSurface = basePalette.textPrimary,
            surfaceVariant = basePalette.surfaceVariant,
            onSurfaceVariant = basePalette.textSecondary,
            outline = basePalette.divider,
            error = basePalette.error,
        )
    }

    val effectivePalette = if (useDyn) {
        basePalette.copy(
            primary = materialScheme.primary,
            onPrimary = materialScheme.onPrimary,
            accent = materialScheme.primary,
            accentContainer = materialScheme.primaryContainer,
            onAccentContainer = materialScheme.onPrimaryContainer,
            secondary = materialScheme.secondary,
            background = if (themeMode == AppThemeMode.AMOLED) basePalette.background else materialScheme.background,
            surface = if (themeMode == AppThemeMode.AMOLED) basePalette.surface else materialScheme.surface,
            surfaceElevated = materialScheme.surfaceContainerHigh,
            surfaceVariant = materialScheme.surfaceVariant,
        )
    } else {
        basePalette
    }

    val materialTypography = Typography(
        displayLarge = DefaultVellumTypography.displayHeading,
        headlineMedium = DefaultVellumTypography.screenHeading,
        titleLarge = DefaultVellumTypography.screenHeading,
        titleMedium = DefaultVellumTypography.sectionHeading,
        titleSmall = DefaultVellumTypography.bookTitleCompact,
        bodyLarge = DefaultVellumTypography.body,
        bodyMedium = DefaultVellumTypography.bodyCompact,
        bodySmall = DefaultVellumTypography.caption,
        labelLarge = DefaultVellumTypography.button,
        labelMedium = DefaultVellumTypography.metadata,
        labelSmall = DefaultVellumTypography.overline,
    )

    CompositionLocalProvider(
        LocalVellumColors provides effectivePalette,
        LocalVellumTypography provides DefaultVellumTypography,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = materialTypography,
            shapes = VellumShapes,
            content = content,
        )
    }
}
