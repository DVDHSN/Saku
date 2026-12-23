package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class SakuExtendedColors(
    val positive: Color,
    val onPositive: Color,
    val warning: Color,
    val onWarning: Color,
    val negative: Color,
    val onNegative: Color,
    val info: Color,
    val onInfo: Color,
    val accentTint: Color,
    val onAccentTint: Color,
    val negativeTint: Color,
    val onNegativeTint: Color,
    val warningTint: Color,
    val onWarningTint: Color,
    val infoTint: Color,
    val onInfoTint: Color,
    val textSecondary: Color,
    val surfaceSecondary: Color,
    val surfaceElevated: Color,
    val hairline: Color
)

private val DarkExtendedColors = SakuExtendedColors(
    positive = DarkPositive,
    onPositive = DarkOnPositive,
    warning = DarkWarning,
    onWarning = DarkOnWarning,
    negative = DarkNegative,
    onNegative = DarkOnNegative,
    info = DarkInfo,
    onInfo = DarkOnInfo,
    accentTint = DarkAccentTint,
    onAccentTint = DarkOnAccentTint,
    negativeTint = DarkNegativeTint,
    onNegativeTint = DarkOnNegativeTint,
    warningTint = DarkWarningTint,
    onWarningTint = DarkOnWarningTint,
    infoTint = DarkInfoTint,
    onInfoTint = DarkOnInfoTint,
    textSecondary = DarkTextSecondary,
    surfaceSecondary = DarkSurfaceSecondary,
    surfaceElevated = DarkSurfaceElevated,
    hairline = DarkOutlineVariant
)

private val LightExtendedColors = SakuExtendedColors(
    positive = LightPositive,
    onPositive = LightOnPositive,
    warning = LightWarning,
    onWarning = LightOnWarning,
    negative = LightNegative,
    onNegative = LightOnNegative,
    info = LightInfo,
    onInfo = LightOnInfo,
    accentTint = LightAccentTint,
    onAccentTint = LightOnAccentTint,
    negativeTint = LightNegativeTint,
    onNegativeTint = LightOnNegativeTint,
    warningTint = LightWarningTint,
    onWarningTint = LightOnWarningTint,
    infoTint = LightInfoTint,
    onInfoTint = LightOnInfoTint,
    textSecondary = LightTextSecondary,
    surfaceSecondary = LightSurfaceSecondary,
    surfaceElevated = LightSurfaceElevated,
    hairline = LightOutlineVariant
)

val LocalSakuColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkAccentTint,
    onPrimaryContainer = DarkOnAccentTint,
    secondary = DarkInfo,
    onSecondary = DarkOnInfo,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkOnSurface,
    tertiary = DarkWarning,
    onTertiary = DarkOnWarning,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkNegative,
    onError = DarkOnNegative,
    errorContainer = DarkNegativeTint,
    onErrorContainer = DarkOnNegativeTint
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightAccentTint,
    onPrimaryContainer = LightOnAccentTint,
    secondary = LightInfo,
    onSecondary = LightOnInfo,
    secondaryContainer = LightSurfaceElevated,
    onSecondaryContainer = LightOnSurface,
    tertiary = LightWarning,
    onTertiary = LightOnWarning,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightNegative,
    onError = LightOnNegative,
    errorContainer = LightNegativeTint,
    onErrorContainer = LightOnNegativeTint
)

private val SakuShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

object SakuTheme {
    val colors: SakuExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSakuColors.current
}

@Composable
fun SakuAppTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalSakuColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SakuTypography,
            shapes = SakuShapes
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content
            )
        }
    }
}
