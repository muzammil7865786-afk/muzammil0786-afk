package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AuroraAmber
import com.example.ui.theme.AuroraBlue
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraRose
import com.example.ui.theme.AuroraViolet
import java.util.UUID

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val searchUrlTemplate: String,
    val homeUrl: String
) {
    GOOGLE(
        id = "google",
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=",
        homeUrl = "https://www.google.com"
    ),
    YOUTUBE(
        id = "youtube",
        displayName = "YouTube",
        searchUrlTemplate = "https://www.youtube.com/results?search_query=",
        homeUrl = "https://www.youtube.com"
    ),
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=",
        homeUrl = "https://duckduckgo.com"
    ),
    BING(
        id = "bing",
        displayName = "Bing",
        searchUrlTemplate = "https://www.bing.com/search?q=",
        homeUrl = "https://www.bing.com"
    );

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

enum class AccentPreset(
    val id: String,
    val label: String,
    val color: Color
) {
    BLUE("blue", "Blue", AuroraBlue),
    EMERALD("emerald", "Emerald", AuroraEmerald),
    VIOLET("violet", "Violet", AuroraViolet),
    ROSE("rose", "Rose", AuroraRose),
    AMBER("amber", "Amber", AuroraAmber);

    companion object {
        fun fromId(id: String?): AccentPreset =
            entries.firstOrNull { it.id == id } ?: BLUE
    }
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "New tab",
    val isIncognito: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopSite: Boolean = false
) {
    val isNewTab: Boolean get() = url.isBlank()
}

data class SavedCredential(
    val id: String,
    val host: String,
    val username: String,
    val password: String,
    val updatedAt: Long
)

data class PendingPasswordPrompt(
    val host: String,
    val originUrl: String,
    val username: String,
    val password: String,
    val isUpdate: Boolean = false
)

enum class SourceMode {
    FULL_BUNDLE,
    RENDERED_DOM,
    RAW_HTML,
    LINKS_ASSETS
}

data class PageAssetLink(
    val type: String, // "BG", "LINK", "SCRIPT", "CSS", "IMAGE"
    val url: String
)

data class ViewSourceState(
    val targetUrl: String = "",
    val pageTitle: String = "",
    val bundledHtml: String = "",
    val renderedHtml: String = "",
    val rawHtml: String = "",
    val extractedCss: String = "",
    val extractedBgUrls: List<String> = emptyList(),
    val mode: SourceMode = SourceMode.FULL_BUNDLE,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val activeSource: String
        get() = when (mode) {
            SourceMode.FULL_BUNDLE -> bundledHtml.ifBlank { renderedHtml }.ifBlank { rawHtml }
            SourceMode.RENDERED_DOM -> renderedHtml.ifBlank { rawHtml }
            SourceMode.RAW_HTML -> rawHtml.ifBlank { renderedHtml }
            SourceMode.LINKS_ASSETS -> bundledHtml.ifBlank { renderedHtml }.ifBlank { rawHtml }
        }
}

data class DiscoverArticle(
    val id: String,
    val title: String,
    val source: String,
    val sourceInitial: String,
    val timeLabel: String,
    val url: String,
    val category: String
)

sealed interface BrowserDestination {
    data object Browser : BrowserDestination
    data class History(val showIncognito: Boolean = false) : BrowserDestination
    data object Bookmarks : BrowserDestination
    data object Passwords : BrowserDestination
    data object Downloads : BrowserDestination
    data object Tabs : BrowserDestination
    data object ViewSource : BrowserDestination
    data object Settings : BrowserDestination
}

data class BrowserSettings(
    val isDarkTheme: Boolean = false,
    val accentPreset: AccentPreset = AccentPreset.BLUE,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val offerSavePasswords: Boolean = true,
    val autoFillSuggestions: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val doNotTrack: Boolean = true,
    val desktopSiteDefault: Boolean = false,
    val textZoom: Int = 100
)
