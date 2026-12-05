package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.pdf.WatermarkConfig
import com.example.pdf.WatermarkStyle
import java.util.Locale

enum class AppLanguage(val code: String) {
    PERSIAN("fa"),
    ENGLISH("en"),
}

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("sayan_reader_prefs", Context.MODE_PRIVATE)

    fun loadLanguage(): AppLanguage {
        val saved = prefs.getString(KEY_LANGUAGE, null)
        if (saved != null) {
            return if (saved == AppLanguage.PERSIAN.code) AppLanguage.PERSIAN else AppLanguage.ENGLISH
        }
        val sysLang = Locale.getDefault().language
        return if (sysLang.equals("fa", ignoreCase = true)) AppLanguage.PERSIAN else AppLanguage.ENGLISH
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun loadAntiScreenshotEnabled(): Boolean {
        return prefs.getBoolean(KEY_ANTI_SCREENSHOT, true)
    }

    fun saveAntiScreenshotEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANTI_SCREENSHOT, enabled).apply()
    }

    fun loadGithubRepo(): String {
        return prefs.getString(KEY_GITHUB_REPO, "") ?: ""
    }

    fun saveGithubRepo(repo: String) {
        prefs.edit().putString(KEY_GITHUB_REPO, repo.trim()).apply()
    }

    fun loadWatermarkConfig(): WatermarkConfig {
        val enabled = prefs.getBoolean(KEY_WM_ENABLED, true)
        val text = prefs.getString(KEY_WM_TEXT, "SAYAN Press") ?: "SAYAN Press"
        val includeLogo = prefs.getBoolean(KEY_WM_LOGO, true)
        val styleName = prefs.getString(KEY_WM_STYLE, WatermarkStyle.DIAGONAL.name)
        val style = runCatching {
            WatermarkStyle.valueOf(styleName ?: WatermarkStyle.DIAGONAL.name)
        }.getOrDefault(WatermarkStyle.DIAGONAL)
        val opacity = prefs.getFloat(KEY_WM_OPACITY, 0.16f).coerceIn(0.06f, 0.50f)
        return WatermarkConfig(
            enabled = enabled,
            text = text,
            includeLogo = includeLogo,
            style = style,
            opacity = opacity,
        )
    }

    fun saveWatermarkConfig(config: WatermarkConfig) {
        prefs.edit()
            .putBoolean(KEY_WM_ENABLED, config.enabled)
            .putString(KEY_WM_TEXT, config.text)
            .putBoolean(KEY_WM_LOGO, config.includeLogo)
            .putString(KEY_WM_STYLE, config.style.name)
            .putFloat(KEY_WM_OPACITY, config.opacity)
            .apply()
    }

    private companion object {
        const val KEY_LANGUAGE = "app_language"
        const val KEY_ANTI_SCREENSHOT = "anti_screenshot_enabled"
        const val KEY_GITHUB_REPO = "github_repo"
        const val KEY_WM_ENABLED = "wm_enabled"
        const val KEY_WM_TEXT = "wm_text"
        const val KEY_WM_LOGO = "wm_logo"
        const val KEY_WM_STYLE = "wm_style"
        const val KEY_WM_OPACITY = "wm_opacity"
    }
}
