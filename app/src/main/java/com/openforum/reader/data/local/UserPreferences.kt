package com.openforum.reader.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色模式"),
    DARK("深色模式"),
    AMOLED("纯黑 OLED")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentIndex: Int = 0, // 0=星夜蓝, 1=翡翠绿, 2=暖琥珀, 3=樱桃粉, 4=极简灰
    val fontSizeScale: Float = 1.0f,
    val compactListMode: Boolean = false,
    val markReadOnOpen: Boolean = true,
    val fabAlpha: Float = 0.88f,
    val showReadingOverview: Boolean = true
)

class UserPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("open_forum_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val modeName = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        return AppSettings(
            themeMode = mode,
            accentIndex = prefs.getInt("accent_index", 0),
            fontSizeScale = prefs.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.35f),
            compactListMode = prefs.getBoolean("compact_list", false),
            markReadOnOpen = prefs.getBoolean("mark_read_on_open", true),
            fabAlpha = prefs.getFloat("fab_alpha", 0.88f).coerceIn(0.3f, 1.0f),
            showReadingOverview = prefs.getBoolean("show_reading_overview", true)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("theme_mode", next.themeMode.name)
            .putInt("accent_index", next.accentIndex)
            .putFloat("font_scale", next.fontSizeScale)
            .putBoolean("compact_list", next.compactListMode)
            .putBoolean("mark_read_on_open", next.markReadOnOpen)
            .putFloat("fab_alpha", next.fabAlpha)
            .putBoolean("show_reading_overview", next.showReadingOverview)
            .apply()
    }
}
