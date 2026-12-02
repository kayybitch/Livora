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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

@Immutable
data class LivoraGlassColors(
    val isDark: Boolean,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val silverAccent: Color,
    val mutedText: Color,
    val dynamicGlow: Color
)

val LocalLivoraColors = staticCompositionLocalOf {
    LivoraGlassColors(
        isDark = true,
        glassFill = GlassFillDark,
        glassFillElevated = GlassFillDarkElevated,
        glassBorder = GlassBorderLight,
        glassHighlight = GlassHighlightTop,
        silverAccent = BrushedSilver,
        mutedText = MutedSilver,
        dynamicGlow = LivoraAccentCyan
    )
}

private val LivoraDarkColorScheme = darkColorScheme(
    primary = PlatinumWhite,
    onPrimary = ObsidianBlack,
    primaryContainer = CharcoalElevated,
    onPrimaryContainer = SoftWhite,
    secondary = BrushedSilver,
    onSecondary = ObsidianBlack,
    secondaryContainer = DarkCharcoal,
    onSecondaryContainer = PlatinumWhite,
    tertiary = LivoraAccentCyan,
    onTertiary = ObsidianBlack,
    background = DeepBlack,
    onBackground = SoftWhite,
    surface = DarkCharcoal,
    onSurface = SoftWhite,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = MutedSilver,
    outline = CharcoalBorder,
    outlineVariant = GlassBorderLight,
    error = LivoraFavoriteCoral,
    onError = ObsidianBlack
)

private val LivoraLightColorScheme = lightColorScheme(
    primary = CharcoalInk,
    onPrimary = PureFrost,
    primaryContainer = SoftMist,
    onPrimaryContainer = CharcoalInk,
    secondary = SilverGraphite,
    onSecondary = PureFrost,
    secondaryContainer = PureFrost,
    onSecondaryContainer = CharcoalInk,
    tertiary = SlateSecondary,
    onTertiary = PureFrost,
    background = FrostWhite,
    onBackground = CharcoalInk,
    surface = PureFrost,
    onSurface = CharcoalInk,
    surfaceVariant = SoftMist,
    onSurfaceVariant = SlateSecondary,
    outline = GlassBorderDark,
    outlineVariant = GlassBorderDark,
    error = Color(0xFFC62828),
    onError = PureFrost
)

val LivoraShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LivoraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicGlowColor: Color? = null,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) LivoraDarkColorScheme else LivoraLightColorScheme
    val glassColors = if (isDark) {
        LivoraGlassColors(
            isDark = true,
            glassFill = GlassFillDark,
            glassFillElevated = GlassFillDarkElevated,
            glassBorder = GlassBorderLight,
            glassHighlight = GlassHighlightTop,
            silverAccent = BrushedSilver,
            mutedText = MutedSilver,
            dynamicGlow = dynamicGlowColor ?: LivoraAccentCyan
        )
    } else {
        LivoraGlassColors(
            isDark = false,
            glassFill = GlassFillLight,
            glassFillElevated = PureFrost,
            glassBorder = GlassBorderDark,
            glassHighlight = Color(0x80FFFFFF),
            silverAccent = SilverGraphite,
            mutedText = SlateSecondary,
            dynamicGlow = dynamicGlowColor ?: SilverGraphite
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalLivoraColors provides glassColors,
        LocalContentColor provides colorScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LivoraTypography,
            shapes = LivoraShapes,
            content = content
        )
    }
}
