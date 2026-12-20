package com.example.base64decode

import android.content.Context
import com.example.base64decode.ui.ThemeMode

/** 테마 설정 저장소 (HistoryStore PREFS와 분리해 설정 독립 유지). */
object AppPrefs {
    private const val PREFS = "b64_app_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_DYNAMIC = "dynamic_color"

    fun getThemeMode(ctx: Context): ThemeMode = try {
        ThemeMode.valueOf(
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        )
    } catch (_: Exception) { ThemeMode.SYSTEM }

    fun setThemeMode(ctx: Context, mode: ThemeMode) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME, mode.name).apply()
    }

    fun isDynamic(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DYNAMIC, true)

    fun setDynamic(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DYNAMIC, v).apply()
    }
}
