package com.tenri.daftarbelanja.ui

import android.content.Context

enum class ThemeMode { SYSTEM, LIGHT, DARK }

interface ThemeStore {
    fun read(): ThemeMode

    fun write(mode: ThemeMode)
}

class SharedPreferencesThemeStore(context: Context) : ThemeStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        "app_appearance",
        Context.MODE_PRIVATE,
    )

    override fun read(): ThemeMode {
        val stored = preferences.getString(KEY_THEME_MODE, null) ?: return ThemeMode.SYSTEM
        return ThemeMode.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }
            ?: ThemeMode.SYSTEM
    }

    override fun write(mode: ThemeMode) {
        preferences.edit().putString(KEY_THEME_MODE, mode.name.lowercase()).apply()
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
    }
}