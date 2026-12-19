package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.config.LocalYakuzaStrings
import com.example.config.stringsFor
import com.example.model.AppLanguage
import com.example.model.ThemeMode

private val CharcoalColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonSoft,
    onPrimaryContainer = CrimsonGlow,
    secondary = SilverMetallic,
    onSecondary = ObsidianBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = SilverBright,
    tertiary = PrivateAccent,
    onTertiary = ObsidianBlack,
    tertiaryContainer = PrivateContainer,
    onTertiaryContainer = Color.White,
    background = CharcoalBase,
    onBackground = SilverBright,
    surface = CharcoalSurface,
    onSurface = SilverBright,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = SilverMuted,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalBase,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalElevated,
    surfaceContainerHighest = CharcoalHigh,
    outline = SilverOutline,
    outlineVariant = SilverOutlineStrong,
    error = CrimsonGlow,
    onError = ObsidianBlack,
)

private val OledColorScheme = CharcoalColorScheme.copy(
    background = Color.Black,
    surface = ObsidianBlack,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF050608),
    surfaceContainer = ObsidianBlack,
    surfaceContainerHigh = Color(0xFF13151B),
    surfaceContainerHighest = Color(0xFF1B1F27),
)

private val YakuzaLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFDE4E7),
    onPrimaryContainer = CrimsonDeep,
    secondary = Color(0xFF3E4654),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightText,
    tertiary = Color(0xFF5D4DC7),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFBDC4D0),
    error = CrimsonDeep,
    onError = Color.White,
)

private val YakuzaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun YakuzaBTheme(
    themeMode: ThemeMode = ThemeMode.CHARCOAL,
    language: AppLanguage = AppLanguage.EN,
    fontScalePercent: Int = 100,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.CHARCOAL -> CharcoalColorScheme
        ThemeMode.OLED -> OledColorScheme
        ThemeMode.LIGHT -> YakuzaLightColorScheme
    }
    val isArabic = language == AppLanguage.AR
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val baseDensity = LocalDensity.current
    val scaleFactor = (fontScalePercent.coerceIn(75, 150) / 100f)
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, scaleFactor) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * scaleFactor
        )
    }
    val typography = remember(isArabic) { yakuzaTypography(isArabic) }
    val strings = remember(language) { stringsFor(language) }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalDensity provides scaledDensity,
        LocalYakuzaStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = YakuzaShapes,
            content = content,
        )
    }
}
