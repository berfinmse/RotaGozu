package com.rotagozu.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Yeşil-turkuaz ana palet. Metin/zemin çiftleri yüksek kontrast verecek şekilde seçildi.
private val LightColors = lightColorScheme(
    primary = Color(0xFF00695C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA7F2E3),
    onPrimaryContainer = Color(0xFF00201B),
    secondary = Color(0xFF2E6B4F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC3EFD5),
    onSecondaryContainer = Color(0xFF002113),
    background = Color(0xFFF5FBF8),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FBF8),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceContainerLow = Color(0xFFEFF5F2),
    surfaceContainer = Color(0xFFE9F0ED),
    surfaceContainerHigh = Color(0xFFE3EAE7),
    surfaceContainerHighest = Color(0xFFDEE5E2),
    outline = Color(0xFF6F7976),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6FDBC9),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = Color(0xFFA7F2E3),
    secondary = Color(0xFFA7D3BA),
    onSecondary = Color(0xFF0F3725),
    secondaryContainer = Color(0xFF284E3B),
    onSecondaryContainer = Color(0xFFC3EFD5),
    background = Color(0xFF0E1513),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0E1513),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B211F),
    surfaceContainerHigh = Color(0xFF252B29),
    surfaceContainerHighest = Color(0xFF303634),
    outline = Color(0xFF899390),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

/** Ayarlardaki seçime göre koyu tema kullanılıyor mu? Harita gibi özel çizimler okur. */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun RotaGozuTheme(isDark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(colorScheme = if (isDark) DarkColors else LightColors, content = content)
    }
}
