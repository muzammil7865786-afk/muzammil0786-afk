package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.BrowserDestination
import com.example.ui.browser.BookmarksScreen
import com.example.ui.browser.BrowserViewModel
import com.example.ui.browser.ChromeMenuOverlay
import com.example.ui.browser.DownloadsScreen
import com.example.ui.browser.HistoryScreen
import com.example.ui.browser.NewTabScreen
import com.example.ui.browser.PasswordsScreen
import com.example.ui.browser.SavePasswordBanner
import com.example.ui.browser.SettingsScreen
import com.example.ui.browser.TabsScreen
import com.example.ui.browser.ViewSourceScreen
import com.example.ui.browser.WebBrowserScreen
import com.example.ui.browser.rememberWebViewPool
import com.example.ui.theme.AuroraBrowserTheme
import com.example.ui.theme.LocalAuroraPalette
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuroraBrowserApp()
        }
    }
}

@Composable
fun AuroraBrowserApp(viewModel: BrowserViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val incognitoHistory by viewModel.incognitoHistory.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val savedCredentials by viewModel.savedCredentials.collectAsStateWithLifecycle()
    val neverSaveHosts by viewModel.neverSaveHosts.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentUrlBookmarked.collectAsStateWithLifecycle()
    val pendingPasswordPrompt by viewModel.pendingPasswordPrompt.collectAsStateWithLifecycle()
    val autofillCandidate by viewModel.autofillCandidate.collectAsStateWithLifecycle()
    val viewSourceState by viewModel.viewSourceState.collectAsStateWithLifecycle()
    val isFindInPageOpen by viewModel.isFindInPageOpen.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showChromeMenu by remember { mutableStateOf(false) }
    var activeToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            activeToast = msg
        }
    }
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2200L)
            activeToast = null
        }
    }

    val webViewPool = rememberWebViewPool(
        activeTab = activeTab,
        settings = settings,
        commands = viewModel.webCommands,
        onPageStarted = viewModel::onPageStarted,
        onProgressChanged = viewModel::onProgressChanged,
        onPageTitleChanged = viewModel::onPageTitleChanged,
        onPageFinished = viewModel::onPageFinished,
        onNavigationChanged = viewModel::onNavigationStateChanged,
        onDomBundleExtracted = viewModel::onDomBundleExtracted,
        onPasswordCaptured = viewModel::onPasswordFormSubmitted,
        onDownloadStarted = viewModel::recordDownload
    )

    // System back button inside active WebView navigates back through page history or home
    BackHandler(enabled = destination == BrowserDestination.Browser && !activeTab.isNewTab) {
        viewModel.goBack()
    }

    AuroraBrowserTheme(
        darkTheme = settings.isDarkTheme,
        accentColor = settings.accentPreset.color
    ) {
        val palette = LocalAuroraPalette.current

        Box(modifier = Modifier.fillMaxSize()) {
            when (destination) {
                BrowserDestination.Browser -> {
                    if (activeTab.isNewTab) {
                        NewTabScreen(
                            isOnline = isOnline,
                            isIncognito = activeTab.isIncognito,
                            isDesktopSite = activeTab.isDesktopSite,
                            tabCount = tabs.size,
                            incognitoHistoryCount = incognitoHistory.size,
                            settings = settings,
                            shortcuts = shortcuts,
                            onSearch = { query, engine ->
                                viewModel.submitQueryOrUrl(query, engine)
                            },
                            onShortcutClick = viewModel::loadUrlInActiveTab,
                            onAddShortcut = viewModel::addShortcut,
                            onDeleteShortcut = viewModel::deleteShortcut,
                            onOpenIncognitoHistory = {
                                viewModel.navigateTo(BrowserDestination.History(showIncognito = true))
                            },
                            onCloseAllIncognito = viewModel::closeAllIncognitoTabs,
                            onOpenViewSource = viewModel::openViewSourceForCurrentPage,
                            onOpenTabs = { viewModel.navigateTo(BrowserDestination.Tabs) },
                            onOpenChromeMenu = { showChromeMenu = true }
                        )
                    } else {
                        WebBrowserScreen(
                            activeTab = activeTab,
                            tabCount = tabs.size,
                            settings = settings,
                            webViewPool = webViewPool,
                            isFindInPageOpen = isFindInPageOpen,
                            autofillCandidate = autofillCandidate,
                            onSubmitUrl = { input -> viewModel.submitQueryOrUrl(input) },
                            onGoHome = viewModel::goHome,
                            onReloadOrStop = viewModel::reloadOrStop,
                            onViewSource = viewModel::openViewSourceForCurrentPage,
                            onOpenTabs = { viewModel.navigateTo(BrowserDestination.Tabs) },
                            onOpenChromeMenu = { showChromeMenu = true },
                            onCloseFindInPage = { viewModel.setFindInPageOpen(false) },
                            onApplyAutofill = viewModel::applyAutofill,
                            onDismissAutofill = viewModel::dismissAutofillCandidate,
                            onPageStarted = viewModel::onPageStarted,
                            onProgressChanged = viewModel::onProgressChanged,
                            onPageTitleChanged = viewModel::onPageTitleChanged,
                            onPageFinished = viewModel::onPageFinished,
                            onNavigationChanged = viewModel::onNavigationStateChanged,
                            onPasswordCaptured = viewModel::onPasswordFormSubmitted,
                            onDownloadStarted = viewModel::recordDownload
                        )
                    }
                }

                is BrowserDestination.History -> HistoryScreen(
                    items = history,
                    incognitoItems = incognitoHistory,
                    initialShowIncognito = (destination as BrowserDestination.History).showIncognito,
                    onOpenUrl = viewModel::loadUrlInActiveTab,
                    onDeleteItem = viewModel::deleteHistoryItem,
                    onClearAll = viewModel::clearHistory,
                    onDeleteIncognitoItem = viewModel::deleteIncognitoHistoryItem,
                    onClearIncognito = viewModel::clearIncognitoHistory,
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.Bookmarks -> BookmarksScreen(
                    items = bookmarks,
                    onOpenUrl = viewModel::loadUrlInActiveTab,
                    onDeleteItem = viewModel::deleteBookmark,
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.Downloads -> DownloadsScreen(
                    items = downloads,
                    onOpenUrl = viewModel::loadUrlInActiveTab,
                    onDeleteItem = viewModel::deleteDownload,
                    onClearAll = viewModel::clearDownloads,
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.Passwords -> PasswordsScreen(
                    credentials = savedCredentials,
                    neverSaveHosts = neverSaveHosts,
                    settings = settings,
                    onToggleOfferSave = viewModel::setOfferSavePasswords,
                    onToggleAutofill = viewModel::setAutoFillSuggestions,
                    onDeleteCredential = viewModel::deleteSavedCredential,
                    onRemoveNeverSave = viewModel::removeNeverSaveHost,
                    onNotify = { msg -> activeToast = msg },
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.Tabs -> TabsScreen(
                    tabs = tabs,
                    activeTabId = activeTab.id,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewTab = { viewModel.createNewTab(incognito = false) },
                    onNewIncognitoTab = { viewModel.createNewTab(incognito = true) },
                    onCloseAllIncognito = viewModel::closeAllIncognitoTabs,
                    onCloseAll = viewModel::closeAllTabs,
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.ViewSource -> ViewSourceScreen(
                    state = viewSourceState,
                    onModeChange = viewModel::setSourceMode,
                    onDownloadSource = viewModel::downloadSourceCodeHtml,
                    onOpenUrl = viewModel::loadUrlInActiveTab,
                    onNotify = { msg -> activeToast = msg },
                    onBack = viewModel::navigateBackToBrowser
                )

                BrowserDestination.Settings -> SettingsScreen(
                    settings = settings,
                    savedPasswordCount = savedCredentials.size,
                    onSelectSearchEngine = viewModel::setSearchEngine,
                    onOpenPasswords = { viewModel.navigateTo(BrowserDestination.Passwords) },
                    onOpenDownloads = { viewModel.navigateTo(BrowserDestination.Downloads) },
                    onSelectDarkTheme = viewModel::setDarkTheme,
                    onSelectAccent = viewModel::setAccentPreset,
                    onToggleOfferSavePasswords = viewModel::setOfferSavePasswords,
                    onToggleJavaScript = viewModel::setJavaScriptEnabled,
                    onToggleDoNotTrack = viewModel::setDoNotTrack,
                    onToggleDesktopDefault = viewModel::setDesktopSiteDefault,
                    onChangeTextZoom = viewModel::setTextZoom,
                    onClearBrowsingData = viewModel::clearBrowsingData,
                    onBack = viewModel::navigateBackToBrowser
                )
            }

            // Chrome-style Three-Dot Overflow Menu
            ChromeMenuOverlay(
                visible = showChromeMenu,
                activeTab = activeTab,
                isBookmarked = isBookmarked,
                onDismiss = { showChromeMenu = false },
                onBack = viewModel::goBack,
                onForward = viewModel::goForward,
                onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                onOpenDownloads = { viewModel.navigateTo(BrowserDestination.Downloads) },
                onReload = viewModel::reloadOrStop,
                onNewTab = { viewModel.createNewTab(incognito = false) },
                onNewIncognitoTab = { viewModel.createNewTab(incognito = true) },
                onOpenHistory = viewModel::openHistory,
                onOpenBookmarks = { viewModel.navigateTo(BrowserDestination.Bookmarks) },
                onOpenPasswords = { viewModel.navigateTo(BrowserDestination.Passwords) },
                onViewSource = viewModel::openViewSourceForCurrentPage,
                onFindInPage = {
                    viewModel.navigateBackToBrowser()
                    viewModel.setFindInPageOpen(true)
                },
                onShare = {
                    if (activeTab.url.isNotBlank()) {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(Intent.EXTRA_TEXT, activeTab.url)
                        }
                        context.startActivity(Intent.createChooser(share, "Share link"))
                    }
                },
                onToggleDesktopSite = viewModel::toggleDesktopSite,
                onOpenSettings = { viewModel.navigateTo(BrowserDestination.Settings) }
            )

            // Chrome-style TOP Floating "Save password?" Popup Banner
            SavePasswordBanner(
                prompt = pendingPasswordPrompt,
                onSave = viewModel::confirmSavePassword,
                onNever = viewModel::neverSavePasswordForPromptHost,
                onDismiss = viewModel::dismissPasswordPrompt,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Minimal Toast Notification Pill
            AnimatedVisibility(
                visible = activeToast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp)
            ) {
                activeToast?.let { msg ->
                    Surface(
                        color = palette.glassBg,
                        shape = CircleShape,
                        shadowElevation = 10.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
