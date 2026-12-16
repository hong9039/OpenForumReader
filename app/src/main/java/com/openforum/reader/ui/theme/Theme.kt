package com.openforum.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.openforum.reader.data.local.AppSettings
import com.openforum.reader.data.local.ThemeMode

val AccentPalettes = listOf(
    "星夜蓝" to Color(0xFF9EB5F0),
    "翡翠绿" to Color(0xFF6CC4A1),
    "暖琥珀" to Color(0xFFE5B567),
    "樱桃粉" to Color(0xFFE08CA0),
    "极简灰" to Color(0xFFA0AEC0)
)

/**
 * 为不同论坛引擎/站点提供辨识度高且柔和的专属色点/色条。
 */
fun forumAccentColor(siteName: String, engine: String): Color {
    val lower = siteName.lowercase()
    return when {
        lower.contains("nga") || engine == "NGA" -> Color(0xFFE5CE9E) // 暖沙金
        lower.contains("4d4y") || lower.contains("hipda") || engine == "DISCUZ_CLASSIC" -> Color(0xFF8B7BB8) // 淡紫
        lower.contains("stage") || lower.contains("s1") -> Color(0xFF8CC084) // 浅绿
        else -> Color(0xFF7AA2F7) // 默认柔和蓝
    }
}

@Composable
fun OpenForumTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val primaryColor = AccentPalettes.getOrElse(settings.accentIndex) { AccentPalettes.first() }.second

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = Color(0xFF101522),
            primaryContainer = Color(0xFF3A496B),
            onPrimaryContainer = Color(0xFFE6EEFF),
            secondary = Color(0xFF8B95B0),
            secondaryContainer = Color(0xFF232834),
            onSecondaryContainer = Color(0xFFD8E0F0),
            background = if (isAmoled) Color.Black else Color(0xFF14161B),
            onBackground = Color(0xFFECEFF4),
            surface = if (isAmoled) Color(0xFF0A0A0D) else Color(0xFF0C0E12),
            onSurface = Color(0xFFECEFF4),
            surfaceVariant = if (isAmoled) Color(0xFF16181E) else Color(0xFF1C2029),
            onSurfaceVariant = Color(0xFF8E95A5),
            outlineVariant = Color(0xFF222630)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF3A5699),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE5FA),
            onPrimaryContainer = Color(0xFF13244A),
            background = Color(0xFFF3F5F9),
            onBackground = Color(0xFF151821),
            surface = Color.White,
            onSurface = Color(0xFF151821),
            surfaceVariant = Color(0xFFE8ECF4),
            onSurfaceVariant = Color(0xFF5D6575),
            outlineVariant = Color(0xFFE0E5EE)
        )
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * settings.fontSizeScale
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
