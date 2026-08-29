package com.gymshark.utils.theme

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

enum class AppThemeMode(val nightMode: Int) {
    Light(AppCompatDelegate.MODE_NIGHT_NO),
    Dark(AppCompatDelegate.MODE_NIGHT_YES);

    val next: AppThemeMode
        get() = if (this == Dark) Light else Dark
}

object ThemeModeStore {
    private const val PREFS = "theme_mode_prefs"
    private const val KEY_MODE = "mode"

    fun current(context: Context): AppThemeMode {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODE, AppThemeMode.Dark.name)
        return AppThemeMode.entries.firstOrNull { it.name == stored } ?: AppThemeMode.Dark
    }

    fun save(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.name)
            .apply()
    }

    fun apply(mode: AppThemeMode) {
        if (AppCompatDelegate.getDefaultNightMode() != mode.nightMode) {
            AppCompatDelegate.setDefaultNightMode(mode.nightMode)
        }
    }

    fun applySaved(context: Context) {
        apply(current(context))
    }
}
