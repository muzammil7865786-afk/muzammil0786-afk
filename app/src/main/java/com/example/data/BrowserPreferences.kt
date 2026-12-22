package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AccentPreset
import com.example.model.BrowserSettings
import com.example.model.SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BrowserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

    private fun loadSettings(): BrowserSettings = BrowserSettings(
        isDarkTheme = prefs.getBoolean(KEY_DARK_THEME, false),
        accentPreset = AccentPreset.fromId(prefs.getString(KEY_ACCENT, AccentPreset.BLUE.id)),
        searchEngine = SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.GOOGLE.id)),
        offerSavePasswords = prefs.getBoolean(KEY_OFFER_SAVE_PW, true),
        autoFillSuggestions = prefs.getBoolean(KEY_AUTOFILL_PW, true),
        javaScriptEnabled = prefs.getBoolean(KEY_JS_ENABLED, true),
        doNotTrack = prefs.getBoolean(KEY_DNT, true),
        desktopSiteDefault = prefs.getBoolean(KEY_DESKTOP_DEFAULT, false),
        textZoom = prefs.getInt(KEY_TEXT_ZOOM, 100).coerceIn(75, 175)
    )

    fun setDarkTheme(isDark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, isDark).apply()
        _settings.value = _settings.value.copy(isDarkTheme = isDark)
    }

    fun setAccentPreset(preset: AccentPreset) {
        prefs.edit().putString(KEY_ACCENT, preset.id).apply()
        _settings.value = _settings.value.copy(accentPreset = preset)
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.edit().putString(KEY_SEARCH_ENGINE, engine.id).apply()
        _settings.value = _settings.value.copy(searchEngine = engine)
    }

    fun setOfferSavePasswords(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OFFER_SAVE_PW, enabled).apply()
        _settings.value = _settings.value.copy(offerSavePasswords = enabled)
    }

    fun setAutoFillSuggestions(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOFILL_PW, enabled).apply()
        _settings.value = _settings.value.copy(autoFillSuggestions = enabled)
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_JS_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(javaScriptEnabled = enabled)
    }

    fun setDoNotTrack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DNT, enabled).apply()
        _settings.value = _settings.value.copy(doNotTrack = enabled)
    }

    fun setDesktopSiteDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP_DEFAULT, enabled).apply()
        _settings.value = _settings.value.copy(desktopSiteDefault = enabled)
    }

    fun setTextZoom(zoom: Int) {
        val clamped = zoom.coerceIn(75, 175)
        prefs.edit().putInt(KEY_TEXT_ZOOM, clamped).apply()
        _settings.value = _settings.value.copy(textZoom = clamped)
    }

    companion object {
        private const val PREFS_NAME = "aurora_browser_prefs"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_ACCENT = "accent_preset"
        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_OFFER_SAVE_PW = "offer_save_passwords"
        private const val KEY_AUTOFILL_PW = "autofill_suggestions"
        private const val KEY_JS_ENABLED = "js_enabled"
        private const val KEY_DNT = "do_not_track"
        private const val KEY_DESKTOP_DEFAULT = "desktop_default"
        private const val KEY_TEXT_ZOOM = "text_zoom"
    }
}
