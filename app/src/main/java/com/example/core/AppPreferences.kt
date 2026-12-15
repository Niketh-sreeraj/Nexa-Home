package com.example.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light (White)"),
    DARK("Dark (Black)");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AppColorPalette(
    val label: String,
    val darkPrimaryHex: Long,
    val darkSecondaryHex: Long,
    val lightPrimaryHex: Long,
    val lightSecondaryHex: Long,
) {
    PURPLE_NEON("Purple & Neon", 0xFFB366FF, 0xFF00F5D4, 0xFFE11D74, 0xFFC026D3),
    PINK_ROSE("Pink & Magenta", 0xFFFF2E93, 0xFFFB7185, 0xFFE11D74, 0xFFEC4899),
    CYBER_CYAN("Cyber Cyan", 0xFF00F5D4, 0xFF38BDF8, 0xFF0284C7, 0xFF06B6D4),
    EMERALD_MINT("Emerald Mint", 0xFF00F5A0, 0xFF34D399, 0xFF059669, 0xFF10B981),
    SOLAR_AMBER("Solar Amber", 0xFFFFB703, 0xFFFB8500, 0xFFD97706, 0xFFF59E0B),
    COBALT_INDIGO("Cobalt Blue", 0xFF60A5FA, 0xFF818CF8, 0xFF2563EB, 0xFF4F46E5);

    companion object {
        fun fromRaw(raw: String?): AppColorPalette =
            entries.firstOrNull { it.name == raw } ?: PURPLE_NEON
    }
}

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.fromRaw(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _colorPalette = MutableStateFlow(AppColorPalette.fromRaw(prefs.getString(KEY_COLOR_PALETTE, AppColorPalette.PURPLE_NEON.name)))
    val colorPalette: StateFlow<AppColorPalette> = _colorPalette.asStateFlow()

    private val _guestModeActive = MutableStateFlow(prefs.getBoolean(KEY_GUEST_MODE, false))
    val guestModeActive: StateFlow<Boolean> = _guestModeActive.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setColorPalette(palette: AppColorPalette) {
        prefs.edit().putString(KEY_COLOR_PALETTE, palette.name).apply()
        _colorPalette.value = palette
    }

    fun setGuestModeActive(active: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_MODE, active).apply()
        _guestModeActive.value = active
    }

    private companion object {
        const val PREFS_NAME = "nexa_app_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_COLOR_PALETTE = "color_palette"
        const val KEY_GUEST_MODE = "guest_mode_active"
    }
}
