package com.yakuzab.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.yakuzab.shared.model.AppLanguage
import com.yakuzab.shared.model.ThemeMode

val YakuzaCrimson = Color(0xFFE11D48)
val YakuzaPrivateAccent = Color(0xFF8B5CF6)
val YakuzaSilver = Color(0xFFD1D5DB)
val YakuzaSuccess = Color(0xFF10B981)

private val CharcoalScheme = darkColorScheme(
    primary = YakuzaCrimson,
    onPrimary = Color.White,
    background = Color(0xFF0A0B0E),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF181B22),
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF272B36),
    tertiary = YakuzaPrivateAccent,
)

private val OledScheme = darkColorScheme(
    primary = YakuzaCrimson,
    onPrimary = Color.White,
    background = Color(0xFF000000),
    surface = Color(0xFF050507),
    surfaceVariant = Color(0xFF101216),
    onBackground = Color(0xFFF9FAFB),
    onSurface = Color(0xFFF9FAFB),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF1F232C),
    tertiary = YakuzaPrivateAccent,
)

private val LightScheme = lightColorScheme(
    primary = YakuzaCrimson,
    onPrimary = Color.White,
    background = Color(0xFFF7F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECEEF2),
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFD1D5DB),
    tertiary = YakuzaPrivateAccent,
)

@Composable
fun YakuzaDesktopTheme(
    themeMode: ThemeMode,
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val scheme = when (themeMode) {
        ThemeMode.CHARCOAL -> CharcoalScheme
        ThemeMode.OLED -> OledScheme
        ThemeMode.LIGHT -> LightScheme
    }
    val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = scheme,
            content = content,
        )
    }
}
