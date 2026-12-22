package com.example.ui.browser

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.WebStorage
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookmarkItem
import com.example.data.BrowserDatabase
import com.example.data.BrowserPreferences
import com.example.data.BrowserRepository
import com.example.data.DownloadItem
import com.example.data.HistoryItem
import com.example.data.PasswordVault
import com.example.data.ShortcutItem
import com.example.model.AccentPreset
import com.example.model.BrowserDestination
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.model.PendingPasswordPrompt
import com.example.model.SavedCredential
import com.example.model.SearchEngine
import com.example.model.SourceMode
import com.example.model.ViewSourceState
import com.example.util.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

sealed interface WebViewCommand {
    data class LoadUrl(val tabId: String, val url: String) : WebViewCommand
    data class Reload(val tabId: String) : WebViewCommand
    data class Stop(val tabId: String) : WebViewCommand
    data class GoBack(val tabId: String) : WebViewCommand
    data class GoForward(val tabId: String) : WebViewCommand
    data class ExtractSource(val tabId: String) : WebViewCommand
    data class FillCredential(val tabId: String, val username: String, val password: String) : WebViewCommand
    data class ClearCache(val tabId: String) : WebViewCommand
    data class DestroyTab(val tabId: String) : WebViewCommand
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val database = BrowserDatabase.getInstance(application)
    private val repository = BrowserRepository(database.browserDao())
    private val preferences = BrowserPreferences(application)
    private val passwordVault = PasswordVault(application)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Streams from DB / Prefs / Vault
    val settings: StateFlow<BrowserSettings> = preferences.settings
    val history: StateFlow<List<HistoryItem>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bookmarks: StateFlow<List<BookmarkItem>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shortcuts: StateFlow<List<ShortcutItem>> = repository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val downloads: StateFlow<List<DownloadItem>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedCredentials: StateFlow<List<SavedCredential>> = passwordVault.credentials
    val neverSaveHosts: StateFlow<Set<String>> = passwordVault.neverSaveHosts

    // Isolated temporary Incognito History (strictly in-memory: never written to Room!)
    // Automatically wiped when all Incognito tabs close or the app process ends.
    private val incognitoIdCounter = AtomicLong(1L)
    private val _incognitoHistory = MutableStateFlow<List<HistoryItem>>(emptyList())
    val incognitoHistory: StateFlow<List<HistoryItem>> = _incognitoHistory.asStateFlow()

    // Tabs state
    private val initialTab = BrowserTab(isDesktopSite = preferences.settings.value.desktopSiteDefault)
    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    val activeTab: StateFlow<BrowserTab> = combine(_tabs, _activeTabId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialTab)

    val isCurrentUrlBookmarked: StateFlow<Boolean> = combine(activeTab, bookmarks) { tab, bm ->
        tab.url.isNotBlank() && bm.any { it.url == tab.url }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Navigation destination
    private val _destination = MutableStateFlow<BrowserDestination>(BrowserDestination.Browser)
    val destination: StateFlow<BrowserDestination> = _destination.asStateFlow()

    // Menus & overlays
    private val _isOnline = MutableStateFlow(checkCurrentConnectivity(application))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _pendingPasswordPrompt = MutableStateFlow<PendingPasswordPrompt?>(null)
    val pendingPasswordPrompt: StateFlow<PendingPasswordPrompt?> = _pendingPasswordPrompt.asStateFlow()

    private val _autofillCandidate = MutableStateFlow<SavedCredential?>(null)
    val autofillCandidate: StateFlow<SavedCredential?> = _autofillCandidate.asStateFlow()

    private val _viewSourceState = MutableStateFlow(ViewSourceState())
    val viewSourceState: StateFlow<ViewSourceState> = _viewSourceState.asStateFlow()

    private val cssLinkRegex = Regex(
        "<link\\b[^>]*rel=[\"'][^\"']*stylesheet[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"']|<link\\b[^>]*href=[\"']([^\"']+)[\"'][^>]*rel=[\"'][^\"']*stylesheet[^\"']*[\"']",
        RegexOption.IGNORE_CASE
    )

    private val _isFindInPageOpen = MutableStateFlow(false)
    val isFindInPageOpen: StateFlow<Boolean> = _isFindInPageOpen.asStateFlow()

    private val _webCommands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 16)
    val webCommands: SharedFlow<WebViewCommand> = _webCommands.asSharedFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity(getApplication())
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureDefaultShortcuts()
        }
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        } catch (_: Exception) {
            // Keep initial connectivity snapshot
        }
    }

    override fun onCleared() {
        _incognitoHistory.value = emptyList()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        super.onCleared()
    }

    private fun checkCurrentConnectivity(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    // Navigation destinations
    fun navigateTo(dest: BrowserDestination) {
        _destination.value = dest
    }

    fun openHistory() {
        _destination.value = BrowserDestination.History(showIncognito = activeTab.value.isIncognito)
    }

    fun navigateBackToBrowser() {
        _destination.value = BrowserDestination.Browser
    }

    // Tabs management
    fun createNewTab(incognito: Boolean = false, initialUrl: String = "") {
        val tab = BrowserTab(
            url = initialUrl,
            title = if (initialUrl.isBlank()) {
                if (incognito) "Incognito Tab" else "New Tab"
            } else {
                UrlUtils.extractDisplayHost(initialUrl).ifBlank { initialUrl }
            },
            isIncognito = incognito,
            isDesktopSite = settings.value.desktopSiteDefault
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        _isFindInPageOpen.value = false
        _autofillCandidate.value = null
        _pendingPasswordPrompt.value = null
        _destination.value = BrowserDestination.Browser
        if (initialUrl.isNotBlank()) {
            _webCommands.tryEmit(WebViewCommand.LoadUrl(tab.id, initialUrl))
        }
    }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
            _isFindInPageOpen.value = false
            updateAutofillCandidateForCurrentTab()
            _destination.value = BrowserDestination.Browser
        }
    }

    fun closeTab(tabId: String) {
        val closingTab = _tabs.value.firstOrNull { it.id == tabId }
        _webCommands.tryEmit(WebViewCommand.DestroyTab(tabId))
        val current = _tabs.value
        if (current.size <= 1) {
            val replacement = BrowserTab(isDesktopSite = settings.value.desktopSiteDefault)
            _tabs.value = listOf(replacement)
            _activeTabId.value = replacement.id
            _autofillCandidate.value = null
            _pendingPasswordPrompt.value = null
            if (closingTab?.isIncognito == true) {
                eraseIncognitoSessionData(showToast = true)
            }
            return
        }
        val remaining = current.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_activeTabId.value == tabId) {
            _activeTabId.value = remaining.last().id
            updateAutofillCandidateForCurrentTab()
        }
        // Automatically erase isolated Incognito history when the last Incognito tab closes
        if (closingTab?.isIncognito == true && remaining.none { it.isIncognito }) {
            eraseIncognitoSessionData(showToast = true)
        }
    }

    fun closeAllIncognitoTabs() {
        val incognitoTabs = _tabs.value.filter { it.isIncognito }
        incognitoTabs.forEach { _webCommands.tryEmit(WebViewCommand.DestroyTab(it.id)) }
        val normalRemaining = _tabs.value.filterNot { it.isIncognito }
        if (normalRemaining.isEmpty()) {
            val fresh = BrowserTab(isDesktopSite = settings.value.desktopSiteDefault)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = normalRemaining
            if (normalRemaining.none { it.id == _activeTabId.value }) {
                _activeTabId.value = normalRemaining.last().id
            }
        }
        _autofillCandidate.value = null
        _pendingPasswordPrompt.value = null
        eraseIncognitoSessionData(showToast = true)
    }

    fun closeAllTabs() {
        val hadIncognito = _tabs.value.any { it.isIncognito }
        _tabs.value.forEach { _webCommands.tryEmit(WebViewCommand.DestroyTab(it.id)) }
        val fresh = BrowserTab(isDesktopSite = settings.value.desktopSiteDefault)
        _tabs.value = listOf(fresh)
        _activeTabId.value = fresh.id
        _autofillCandidate.value = null
        _pendingPasswordPrompt.value = null
        if (hadIncognito) {
            eraseIncognitoSessionData(showToast = false)
        }
        _destination.value = BrowserDestination.Browser
    }

    private fun eraseIncognitoSessionData(showToast: Boolean) {
        val hadEntries = _incognitoHistory.value.isNotEmpty()
        _incognitoHistory.value = emptyList()
        if (showToast && hadEntries) {
            emitToast("Incognito history automatically cleared")
        }
    }

    // URL & Search loading
    fun submitQueryOrUrl(rawInput: String, engineOverride: SearchEngine? = null) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        if (UrlUtils.isViewSourceUrl(trimmed)) {
            val inner = UrlUtils.stripViewSourcePrefix(trimmed)
            val target = UrlUtils.resolveInputToUrl(inner, engineOverride ?: settings.value.searchEngine)
            if (target.isNotBlank()) {
                openViewSourceForUrl(target)
            }
            return
        }

        val resolved = UrlUtils.resolveInputToUrl(trimmed, engineOverride ?: settings.value.searchEngine)
        loadUrlInActiveTab(resolved)
    }

    fun loadUrlInActiveTab(url: String) {
        if (url.isBlank()) return
        val tabId = _activeTabId.value
        _isFindInPageOpen.value = false
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(
                        url = url,
                        title = UrlUtils.extractDisplayHost(url).ifBlank { url },
                        isLoading = true,
                        progress = 15
                    )
                } else it
            }
        }
        _destination.value = BrowserDestination.Browser
        _webCommands.tryEmit(WebViewCommand.LoadUrl(tabId, url))
    }

    fun goHome() {
        val tabId = _activeTabId.value
        _isFindInPageOpen.value = false
        _autofillCandidate.value = null
        _pendingPasswordPrompt.value = null
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(
                        url = "",
                        title = if (it.isIncognito) "Incognito Tab" else "New Tab",
                        isLoading = false,
                        progress = 0,
                        canGoBack = false,
                        canGoForward = false
                    )
                } else it
            }
        }
    }

    fun goBack() {
        val tab = activeTab.value
        if (tab.canGoBack) {
            _webCommands.tryEmit(WebViewCommand.GoBack(tab.id))
        } else if (!tab.isNewTab) {
            goHome()
        }
    }

    fun goForward() {
        val tab = activeTab.value
        if (tab.canGoForward) {
            _webCommands.tryEmit(WebViewCommand.GoForward(tab.id))
        }
    }

    fun reloadOrStop() {
        val tab = activeTab.value
        if (tab.isNewTab) return
        if (tab.isLoading) {
            _webCommands.tryEmit(WebViewCommand.Stop(tab.id))
        } else {
            _webCommands.tryEmit(WebViewCommand.Reload(tab.id))
        }
    }

    fun toggleDesktopSite() {
        val tabId = _activeTabId.value
        var shouldReload = false
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    shouldReload = !it.isNewTab
                    it.copy(isDesktopSite = !it.isDesktopSite)
                } else it
            }
        }
        if (shouldReload) {
            _webCommands.tryEmit(WebViewCommand.Reload(tabId))
        }
    }

    fun setFindInPageOpen(open: Boolean) {
        _isFindInPageOpen.value = open
    }

    // WebView callbacks
    fun onPageStarted(tabId: String, url: String) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 15
                    )
                } else it
            }
        }
        if (tabId == _activeTabId.value) {
            updateAutofillCandidateForUrl(url)
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(progress = progress, isLoading = progress in 1..99)
                } else it
            }
        }
    }

    fun onPageTitleChanged(tabId: String, title: String) {
        if (title.isBlank()) return
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(title = title) else it
            }
        }
    }

    fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        var isIncognito = false
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    isIncognito = it.isIncognito
                    it.copy(
                        url = url,
                        title = title.ifBlank { UrlUtils.extractDisplayHost(url).ifBlank { url } },
                        isLoading = false,
                        progress = 100,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward
                    )
                } else it
            }
        }
        if (isIncognito) {
            // Record ONLY in isolated in-memory Incognito history
            if (url.isNotBlank() && !url.startsWith("about:") && !url.startsWith("view-source:")) {
                val entry = HistoryItem(
                    id = incognitoIdCounter.getAndIncrement(),
                    title = title.ifBlank { UrlUtils.extractDisplayHost(url).ifBlank { url } },
                    url = url,
                    visitedAt = System.currentTimeMillis()
                )
                _incognitoHistory.update { list -> listOf(entry) + list.take(299) }
            }
        } else {
            viewModelScope.launch {
                repository.addHistory(title, url)
            }
        }
        if (tabId == _activeTabId.value) {
            updateAutofillCandidateForUrl(url)
        }
    }

    fun onNavigationStateChanged(tabId: String, canGoBack: Boolean, canGoForward: Boolean) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(canGoBack = canGoBack, canGoForward = canGoForward) else it
            }
        }
    }

    // View Source feature (Full HTML + CSS + Computed Backgrounds + Raw Server HTML)
    fun openViewSourceForCurrentPage() {
        val tab = activeTab.value
        if (tab.isNewTab) {
            _viewSourceState.value = ViewSourceState(
                targetUrl = "",
                pageTitle = "",
                isLoading = false,
                errorMessage = "Open any website first to inspect its HTML source code."
            )
            _destination.value = BrowserDestination.ViewSource
            return
        }
        _viewSourceState.value = ViewSourceState(
            targetUrl = tab.url,
            pageTitle = tab.title,
            mode = SourceMode.FULL_BUNDLE,
            isLoading = true
        )
        _destination.value = BrowserDestination.ViewSource
        _webCommands.tryEmit(WebViewCommand.ExtractSource(tab.id))
        fetchRawHtmlAndStylesInBackground(tab.url)
    }

    fun openViewSourceForUrl(url: String) {
        _viewSourceState.value = ViewSourceState(
            targetUrl = url,
            pageTitle = UrlUtils.extractDisplayHost(url).ifBlank { url },
            mode = SourceMode.FULL_BUNDLE,
            isLoading = true
        )
        _destination.value = BrowserDestination.ViewSource
        fetchRawHtmlAndStylesInBackground(url)
    }

    fun onDomSourceExtracted(html: String) {
        onDomBundleExtracted(html = html, css = "", bgUrls = emptyList())
    }

    fun onDomBundleExtracted(html: String, css: String, bgUrls: List<String>) {
        _viewSourceState.update { state ->
            val mergedCss = buildMergedCss(state.extractedCss, css)
            val mergedBg = (state.extractedBgUrls + bgUrls).distinct()
            val bestHtml = html.ifBlank { state.renderedHtml }
            val bundled = composeFullBundle(
                baseUrl = state.targetUrl,
                html = bestHtml.ifBlank { state.rawHtml },
                css = mergedCss,
                bgUrls = mergedBg
            )
            state.copy(
                renderedHtml = bestHtml,
                extractedCss = mergedCss,
                extractedBgUrls = mergedBg,
                bundledHtml = bundled,
                isLoading = false,
                errorMessage = if (bestHtml.isBlank() && state.rawHtml.isBlank()) {
                    "Could not extract page source."
                } else null
            )
        }
    }

    fun setSourceMode(mode: SourceMode) {
        _viewSourceState.update { it.copy(mode = mode) }
        val current = _viewSourceState.value
        if (mode == SourceMode.RAW_HTML && current.rawHtml.isBlank() && current.targetUrl.isNotBlank()) {
            fetchRawHtmlAndStylesInBackground(current.targetUrl)
        }
    }

    private fun fetchRawHtmlAndStylesInBackground(url: String) {
        if (!isSafePublicHttpUrl(url)) {
            _viewSourceState.update { state ->
                if (state.renderedHtml.isNotBlank()) state else state.copy(
                    isLoading = false,
                    errorMessage = "Only public http/https pages can be fetched directly."
                )
            }
            return
        }
        viewModelScope.launch {
            val (rawHtml, fetchedStyles) = withContext(Dispatchers.IO) {
                val html = try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 AuroraBrowser/1.0")
                        .build()
                    httpClient.newCall(req).execute().use { response ->
                        if (response.isSuccessful) response.body?.string().orEmpty() else ""
                    }
                } catch (_: Exception) {
                    ""
                }

                // Safely fetch publicly linked external stylesheets so page backgrounds & layout styles
                // are included in the Full + BG bundle without bypassing any auth or private network rules.
                val cssBuilder = StringBuilder()
                if (html.isNotBlank()) {
                    val baseUri = try { URI(url) } catch (_: Exception) { null }
                    val sheetUrls = cssLinkRegex.findAll(html)
                        .mapNotNull { m ->
                            val rawHref = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
                            if (rawHref.isBlank() || rawHref.startsWith("data:")) return@mapNotNull null
                            try {
                                baseUri?.resolve(rawHref)?.toString() ?: rawHref
                            } catch (_: Exception) {
                                null
                            }
                        }
                        .distinct()
                        .take(6)
                        .toList()

                    for (sheetUrl in sheetUrls) {
                        if (!isSafePublicHttpUrl(sheetUrl)) continue
                        try {
                            val req = Request.Builder()
                                .url(sheetUrl)
                                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 AuroraBrowser/1.0")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val body = resp.body?.string().orEmpty()
                                    if (body.isNotBlank() && body.length <= 250_000) {
                                        cssBuilder.append("/* Source: ").append(sheetUrl).append(" */\n")
                                        cssBuilder.append(body).append("\n\n")
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                html to cssBuilder.toString()
            }

            _viewSourceState.update { state ->
                if (state.targetUrl != url) return@update state
                val updatedRaw = if (rawHtml.isNotBlank()) rawHtml else state.rawHtml
                val mergedCss = buildMergedCss(state.extractedCss, fetchedStyles)
                val baseHtml = state.renderedHtml.ifBlank { updatedRaw }
                val bgFromCss = extractBgUrlsFromCss(mergedCss)
                val mergedBg = (state.extractedBgUrls + bgFromCss).distinct()
                val bundled = composeFullBundle(
                    baseUrl = state.targetUrl,
                    html = baseHtml,
                    css = mergedCss,
                    bgUrls = mergedBg
                )
                state.copy(
                    rawHtml = updatedRaw,
                    extractedCss = mergedCss,
                    extractedBgUrls = mergedBg,
                    bundledHtml = bundled,
                    isLoading = false,
                    errorMessage = if (baseHtml.isBlank()) {
                        "Unable to load source code. Check your internet connection."
                    } else null
                )
            }
        }
    }

    private fun buildMergedCss(existing: String, incoming: String): String {
        val a = existing.trim()
        val b = incoming.trim()
        return when {
            a.isEmpty() -> b
            b.isEmpty() -> a
            a.contains(b.take(120)) -> a
            else -> "$a\n\n/* === Linked Stylesheets === */\n$b"
        }
    }

    private fun extractBgUrlsFromCss(css: String): List<String> {
        if (css.isBlank()) return emptyList()
        val regex = Regex("background(?:-image)?\\s*:[^;{}]*url\\([\"']?([^\"')]+)[\"']?\\)", RegexOption.IGNORE_CASE)
        return regex.findAll(css)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() && !it.startsWith("data:") }
            .distinct()
            .take(40)
            .toList()
    }

    private fun composeFullBundle(
        baseUrl: String,
        html: String,
        css: String,
        bgUrls: List<String>
    ): String {
        if (html.isBlank()) return ""
        val withDoctype = if (html.trimStart().startsWith("<!DOCTYPE", ignoreCase = true)) {
            html
        } else {
            "<!DOCTYPE html>\n$html"
        }
        val injections = buildString {
            if (baseUrl.isNotBlank() && !withDoctype.contains("<base ", ignoreCase = true)) {
                val safeBase = baseUrl.replace("\"", "&quot;")
                append("\n<base href=\"").append(safeBase).append("\">")
            }
            if (css.isNotBlank() || bgUrls.isNotEmpty()) {
                append("\n<!-- Aurora Bundled Styles & Background Rules -->\n")
                if (bgUrls.isNotEmpty()) {
                    append("<!-- Detected Background Images:\n")
                    bgUrls.take(25).forEach { append("  - ").append(it.replace("-->", "")).append("\n") }
                    append("-->\n")
                }
                if (css.isNotBlank()) {
                    val safeCss = css.replace("</style", "<\\/style", ignoreCase = true)
                    append("<style id=\"aurora-bundled-styles\">\n")
                    append(safeCss)
                    append("\n</style>\n")
                }
            }
        }
        val headCloseIdx = withDoctype.indexOf("</head>", ignoreCase = true)
        return if (headCloseIdx >= 0 && injections.isNotBlank()) {
            withDoctype.substring(0, headCloseIdx) + injections + withDoctype.substring(headCloseIdx)
        } else if (injections.isNotBlank()) {
            "$injections\n$withDoctype"
        } else {
            withDoctype
        }
    }

    private fun isSafePublicHttpUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host ?: return false
            if (host.equals("localhost", ignoreCase = true) || host == "127.0.0.1" || host == "::1") {
                return false
            }
            val addr = InetAddress.getByName(host)
            !(addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress)
        } catch (_: Exception) {
            false
        }
    }

    // Password capture & Chrome-style save popup
    fun onPasswordFormSubmitted(tabId: String, host: String, originUrl: String, username: String, password: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isIncognito) return
        if (!settings.value.offerSavePasswords) return
        val cleanHost = host.trim().lowercase().removePrefix("www.")
        if (cleanHost.isBlank() || password.isBlank()) return
        if (passwordVault.isNeverSaveHost(cleanHost)) return
        if (passwordVault.hasExactCredential(cleanHost, username, password)) return

        val isUpdate = passwordVault.hasDifferentPasswordForAccount(cleanHost, username, password)
        _pendingPasswordPrompt.value = PendingPasswordPrompt(
            host = cleanHost,
            originUrl = originUrl,
            username = username.trim(),
            password = password,
            isUpdate = isUpdate
        )
    }

    fun confirmSavePassword(username: String, password: String) {
        val prompt = _pendingPasswordPrompt.value ?: return
        passwordVault.saveCredential(prompt.host, username, password)
        _pendingPasswordPrompt.value = null
        updateAutofillCandidateForCurrentTab()
        emitToast("Password saved securely")
    }

    fun dismissPasswordPrompt() {
        _pendingPasswordPrompt.value = null
    }

    fun neverSavePasswordForPromptHost() {
        val prompt = _pendingPasswordPrompt.value ?: return
        passwordVault.addNeverSaveHost(prompt.host)
        _pendingPasswordPrompt.value = null
        emitToast("Won't ask again for ${prompt.host}")
    }

    fun applyAutofill(credential: SavedCredential) {
        _webCommands.tryEmit(
            WebViewCommand.FillCredential(
                tabId = _activeTabId.value,
                username = credential.username,
                password = credential.password
            )
        )
        _autofillCandidate.value = null
        emitToast("Filled login for ${credential.host}")
    }

    fun dismissAutofillCandidate() {
        _autofillCandidate.value = null
    }

    private fun updateAutofillCandidateForCurrentTab() {
        updateAutofillCandidateForUrl(activeTab.value.url)
    }

    private fun updateAutofillCandidateForUrl(url: String) {
        if (!settings.value.autoFillSuggestions || activeTab.value.isIncognito || url.isBlank()) {
            _autofillCandidate.value = null
            return
        }
        val host = UrlUtils.extractDisplayHost(url)
        val match = passwordVault.findCredentialsForHost(host).firstOrNull()
        _autofillCandidate.value = match
    }

    fun deleteSavedCredential(id: String) {
        passwordVault.deleteCredential(id)
        updateAutofillCandidateForCurrentTab()
    }

    fun removeNeverSaveHost(host: String) {
        passwordVault.removeNeverSaveHost(host)
    }

    // Bookmarks, History, Shortcuts, Downloads
    fun toggleBookmarkCurrentPage() {
        val tab = activeTab.value
        if (tab.isNewTab) return
        viewModelScope.launch {
            val added = repository.toggleBookmark(tab.title, tab.url)
            emitToast(if (added) "Bookmarked!" else "Bookmark removed")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistory(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            emitToast("Browsing history cleared")
        }
    }

    fun deleteIncognitoHistoryItem(id: Long) {
        _incognitoHistory.update { list -> list.filterNot { it.id == id } }
    }

    fun clearIncognitoHistory() {
        _incognitoHistory.value = emptyList()
        emitToast("Incognito history cleared")
    }

    /**
     * Downloads the full HTML source code as a .html file into the device's Downloads folder
     * and logs it inside the browser's Downloads library.
     */
    fun downloadSourceCodeHtml(pageUrl: String, htmlContent: String) {
        if (htmlContent.isBlank()) {
            emitToast("No source code available to download")
            return
        }
        viewModelScope.launch {
            val host = UrlUtils.extractDisplayHost(pageUrl).ifBlank { "page" }
            val safeBase = host.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48).ifBlank { "page" }
            val fileName = "${safeBase}_source_${System.currentTimeMillis() % 100000}.html"
            val context: Context = getApplication()
            val saved = withContext(Dispatchers.IO) {
                try {
                    val bytes = htmlContent.toByteArray(Charsets.UTF_8)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(MediaStore.Downloads.MIME_TYPE, "text/html")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: return@withContext false
                        resolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: return@withContext false
                        true
                    } else {
                        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        if (!dir.exists()) dir.mkdirs()
                        val target = File(dir, fileName)
                        FileOutputStream(target).use { it.write(bytes) }
                        true
                    }
                } catch (_: Exception) {
                    // Fallback inside app's private Downloads directory so file is never lost
                    try {
                        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "")
                        if (!fallbackDir.exists()) fallbackDir.mkdirs()
                        File(fallbackDir, fileName).writeText(htmlContent, Charsets.UTF_8)
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }
            if (saved) {
                repository.addDownload(fileName, pageUrl.ifBlank { "view-source:local" })
                emitToast("Saved $fileName to Downloads!")
            } else {
                emitToast("Could not save source file")
            }
        }
    }

    fun addShortcut(name: String, normalizedUrl: String) {
        viewModelScope.launch {
            repository.addShortcut(name, normalizedUrl)
            emitToast("Shortcut added!")
        }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            repository.deleteShortcut(id)
            emitToast("Shortcut removed")
        }
    }

    fun recordDownload(fileName: String, url: String) {
        viewModelScope.launch {
            repository.addDownload(fileName, url)
            emitToast("Downloading $fileName")
        }
    }

    fun deleteDownload(id: Long) {
        viewModelScope.launch { repository.deleteDownload(id) }
    }

    fun clearDownloads() {
        viewModelScope.launch { repository.clearDownloads() }
    }

    // Settings mutations
    fun setDarkTheme(isDark: Boolean) = preferences.setDarkTheme(isDark)
    fun toggleTheme() = preferences.setDarkTheme(!settings.value.isDarkTheme)
    fun setAccentPreset(preset: AccentPreset) {
        preferences.setAccentPreset(preset)
        emitToast("Accent updated")
    }
    fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)
    fun setOfferSavePasswords(enabled: Boolean) = preferences.setOfferSavePasswords(enabled)
    fun setAutoFillSuggestions(enabled: Boolean) = preferences.setAutoFillSuggestions(enabled)
    fun setJavaScriptEnabled(enabled: Boolean) = preferences.setJavaScriptEnabled(enabled)
    fun setDoNotTrack(enabled: Boolean) = preferences.setDoNotTrack(enabled)
    fun setDesktopSiteDefault(enabled: Boolean) = preferences.setDesktopSiteDefault(enabled)
    fun setTextZoom(zoom: Int) = preferences.setTextZoom(zoom)

    fun clearBrowsingData(clearHistory: Boolean, clearCookiesAndCache: Boolean, clearPasswords: Boolean) {
        viewModelScope.launch {
            if (clearHistory) repository.clearHistory()
            if (clearCookiesAndCache) {
                try {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                } catch (_: Exception) {
                }
                _tabs.value.forEach { _webCommands.tryEmit(WebViewCommand.ClearCache(it.id)) }
            }
            if (clearPasswords) {
                passwordVault.clearAllCredentials()
            }
            emitToast("Browsing data cleared")
        }
    }
}
