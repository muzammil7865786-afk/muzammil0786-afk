package com.example.ui.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import com.example.R
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.model.SavedCredential
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.IncognitoBg
import com.example.ui.theme.IncognitoSurface
import com.example.ui.theme.IncognitoToolbar
import com.example.ui.theme.LocalAuroraPalette
import com.example.util.UrlUtils
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import org.json.JSONTokener

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36 AuroraBrowser/1.0"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 AuroraBrowser/1.0"

/**
 * Safely scoped JS bridge that only accepts password form capture events
 * from active top-level http/https pages when not in Incognito.
 */
private class AuroraPasswordBridge(
    private val tabId: String,
    private val onCredentialCaptured: (tabId: String, host: String, originUrl: String, username: String, password: String) -> Unit
) {
    @JavascriptInterface
    fun onFormSubmitted(host: String?, originUrl: String?, username: String?, password: String?) {
        val safeUrl = originUrl.orEmpty()
        if (!UrlUtils.isSafeWebScheme(safeUrl)) return
        val safePw = password.orEmpty()
        if (safePw.isBlank() || safePw.length > 512) return
        val safeHost = host.orEmpty().ifBlank { UrlUtils.extractDisplayHost(safeUrl) }
        if (safeHost.isBlank()) return
        onCredentialCaptured(
            tabId,
            safeHost.take(160),
            safeUrl.take(512),
            username.orEmpty().take(200),
            safePw
        )
    }
}

private val PASSWORD_OBSERVER_JS = """
(function() {
  if (window.__auroraPwHooked) return;
  window.__auroraPwHooked = true;
  var lastKey = '';
  function findUsername(scope) {
    var root = scope || document;
    var selectors = [
      'input[autocomplete*="username" i]',
      'input[autocomplete*="email" i]',
      'input[type="email"]',
      'input[name*="user" i]',
      'input[name*="email" i]',
      'input[name*="login" i]',
      'input[id*="user" i]',
      'input[id*="email" i]',
      'input[type="text"]'
    ];
    for (var i = 0; i < selectors.length; i++) {
      var list = root.querySelectorAll(selectors[i]);
      for (var j = 0; j < list.length; j++) {
        var el = list[j];
        if (el.value && el.value.trim().length > 0 && el.offsetParent !== null) {
          return el.value.trim();
        }
      }
    }
    return '';
  }
  function captureFrom(scope) {
    var root = scope || document;
    var pwInputs = root.querySelectorAll('input[type="password"]');
    var pw = '';
    for (var i = 0; i < pwInputs.length; i++) {
      if (pwInputs[i].value && pwInputs[i].value.length > 0) {
        pw = pwInputs[i].value;
        break;
      }
    }
    if (!pw) {
      var allPw = document.querySelectorAll('input[type="password"]');
      for (var k = 0; k < allPw.length; k++) {
        if (allPw[k].value && allPw[k].value.length > 0) {
          pw = allPw[k].value;
          break;
        }
      }
    }
    if (!pw) return;
    var user = findUsername(root) || findUsername(document);
    var key = location.hostname + '|' + user + '|' + pw;
    if (key === lastKey) return;
    lastKey = key;
    if (window.AuroraPasswordBridge && window.AuroraPasswordBridge.onFormSubmitted) {
      window.AuroraPasswordBridge.onFormSubmitted(location.hostname, location.href, user, pw);
    }
  }
  document.addEventListener('submit', function(e) {
    captureFrom(e.target);
  }, true);
  document.addEventListener('click', function(e) {
    var btn = e.target && e.target.closest ? e.target.closest('button,input[type="submit"],[role="button"]') : null;
    if (!btn) return;
    var form = btn.closest('form');
    captureFrom(form || document);
  }, true);
  document.addEventListener('keydown', function(e) {
    if (e.key === 'Enter' && e.target && e.target.type === 'password') {
      captureFrom(e.target.closest('form') || document);
    }
  }, true);
  document.addEventListener('change', function(e) {
    if (e.target && e.target.type === 'password' && e.target.value) {
      captureFrom(e.target.closest('form') || document);
    }
  }, true);
})();
""".trimIndent()

private val EXTRACT_FULL_BUNDLE_JS = """
(function() {
  var html = document.documentElement ? document.documentElement.outerHTML : '';
  var cssChunks = [];
  var bgUrls = [];
  function pushBg(val) {
    if (!val || val === 'none') return;
    var matches = val.match(/url\((['"]?)([^"')]+)\1\)/gi) || [];
    for (var i = 0; i < matches.length; i++) {
      var u = matches[i].replace(/^url\((['"]?)/i, '').replace(/(['"]?)\)$/i, '').trim();
      if (u && u.indexOf('data:') !== 0 && bgUrls.indexOf(u) === -1 && bgUrls.length < 40) {
        bgUrls.push(u);
      }
    }
  }
  try {
    var htmlStyle = getComputedStyle(document.documentElement);
    var bodyStyle = getComputedStyle(document.body || document.documentElement);
    var computedHeader = '/* Computed Page Background & Typography */\n' +
      'html {\n  background-color: ' + htmlStyle.backgroundColor + ';\n  background-image: ' + htmlStyle.backgroundImage + ';\n  background-size: ' + htmlStyle.backgroundSize + ';\n  background-position: ' + htmlStyle.backgroundPosition + ';\n  background-repeat: ' + htmlStyle.backgroundRepeat + ';\n}\n' +
      'body {\n  background-color: ' + bodyStyle.backgroundColor + ';\n  background-image: ' + bodyStyle.backgroundImage + ';\n  background-size: ' + bodyStyle.backgroundSize + ';\n  background-position: ' + bodyStyle.backgroundPosition + ';\n  background-repeat: ' + bodyStyle.backgroundRepeat + ';\n  color: ' + bodyStyle.color + ';\n  font-family: ' + bodyStyle.fontFamily + ';\n}';
    cssChunks.push(computedHeader);
    pushBg(htmlStyle.backgroundImage);
    pushBg(bodyStyle.backgroundImage);
  } catch (e) {}
  try {
    var els = document.querySelectorAll('div,section,header,main,footer,article,body,html');
    for (var eIdx = 0; eIdx < Math.min(els.length, 250); eIdx++) {
      var cs = getComputedStyle(els[eIdx]);
      if (cs && cs.backgroundImage && cs.backgroundImage !== 'none') {
        pushBg(cs.backgroundImage);
      }
    }
  } catch (e) {}
  try {
    var sheets = document.styleSheets || [];
    for (var s = 0; s < sheets.length; s++) {
      try {
        var rules = sheets[s].cssRules;
        if (!rules) continue;
        var block = [];
        for (var r = 0; r < rules.length; r++) {
          block.push(rules[r].cssText);
          if (block.length > 600) break;
        }
        if (block.length > 0) {
          cssChunks.push('/* Stylesheet ' + (sheets[s].href || 'inline') + ' */\n' + block.join('\n'));
        }
      } catch (crossOriginErr) {
        // Cross-origin stylesheet rules are protected by browser same-origin policy;
        // public stylesheets are fetched safely via OkHttp in the app layer.
      }
    }
  } catch (e) {}
  return JSON.stringify({
    html: html,
    css: cssChunks.join('\n\n').slice(0, 300000),
    bgUrls: bgUrls
  });
})();
""".trimIndent()

private val DESKTOP_VIEWPORT_JS = """
(function() {
  var meta = document.querySelector('meta[name="viewport"]');
  if (!meta) {
    meta = document.createElement('meta');
    meta.name = 'viewport';
    document.head && document.head.appendChild(meta);
  }
  if (meta) {
    meta.setAttribute('content', 'width=1280, initial-scale=0.35, minimum-scale=0.25, maximum-scale=5.0, user-scalable=yes');
  }
})();
""".trimIndent()

private val MOBILE_VIEWPORT_JS = """
(function() {
  var meta = document.querySelector('meta[name="viewport"]');
  if (meta && meta.getAttribute('content') && meta.getAttribute('content').indexOf('width=1280') >= 0) {
    meta.setAttribute('content', 'width=device-width, initial-scale=1.0, user-scalable=yes');
  }
})();
""".trimIndent()

/**
 * Manages live WebView instances across tabs so pages persist cleanly when navigating
 * to View Source, History, Bookmarks, Settings, or switching tabs.
 */
@Composable
fun rememberWebViewPool(
    activeTab: BrowserTab,
    settings: BrowserSettings,
    commands: SharedFlow<WebViewCommand>,
    onPageStarted: (String, String) -> Unit,
    onProgressChanged: (String, Int) -> Unit,
    onPageTitleChanged: (String, String) -> Unit,
    onPageFinished: (String, String, String, Boolean, Boolean) -> Unit,
    onNavigationChanged: (String, Boolean, Boolean) -> Unit,
    onDomBundleExtracted: (html: String, css: String, bgUrls: List<String>) -> Unit,
    onPasswordCaptured: (String, String, String, String, String) -> Unit,
    onDownloadStarted: (String, String) -> Unit
): WebViewPool {
    val context = LocalContext.current
    val pool = remember { WebViewPool(context) }
    val latestActiveTab by rememberUpdatedState(activeTab)
    val latestSettings by rememberUpdatedState(settings)

    LaunchedEffect(Unit) {
        commands.collect { cmd ->
            val currentTab = latestActiveTab
            val currentSettings = latestSettings
            when (cmd) {
                is WebViewCommand.LoadUrl -> {
                    pool.clearCrash(cmd.tabId)
                    val wv = pool.getOrCreate(
                        tabId = cmd.tabId,
                        isIncognito = currentTab.isIncognito,
                        settings = currentSettings,
                        isDesktopSite = currentTab.isDesktopSite,
                        onPageStarted = onPageStarted,
                        onProgressChanged = onProgressChanged,
                        onPageTitleChanged = onPageTitleChanged,
                        onPageFinished = onPageFinished,
                        onNavigationChanged = onNavigationChanged,
                        onPasswordCaptured = onPasswordCaptured,
                        onDownloadStarted = onDownloadStarted
                    )
                    pool.setDesktopMode(cmd.tabId, currentTab.isDesktopSite)
                    pool.applySettingsIfNeeded(wv, cmd.tabId, currentSettings, currentTab.isDesktopSite, currentTab.isIncognito)
                    wv.loadUrl(cmd.url)
                }

                is WebViewCommand.Reload -> {
                    val crashedUrl = pool.crashedUrls[cmd.tabId]
                    pool.clearCrash(cmd.tabId)
                    pool.setDesktopMode(cmd.tabId, currentTab.isDesktopSite)
                    val existing = pool.get(cmd.tabId)
                    if (existing != null) {
                        pool.applySettingsIfNeeded(existing, cmd.tabId, currentSettings, currentTab.isDesktopSite, currentTab.isIncognito)
                        existing.reload()
                    } else {
                        val recoverUrl = crashedUrl.orEmpty().ifBlank { currentTab.url }
                        if (recoverUrl.isNotBlank()) {
                            val wv = pool.getOrCreate(
                                tabId = cmd.tabId,
                                isIncognito = currentTab.isIncognito,
                                settings = currentSettings,
                                isDesktopSite = currentTab.isDesktopSite,
                                onPageStarted = onPageStarted,
                                onProgressChanged = onProgressChanged,
                                onPageTitleChanged = onPageTitleChanged,
                                onPageFinished = onPageFinished,
                                onNavigationChanged = onNavigationChanged,
                                onPasswordCaptured = onPasswordCaptured,
                                onDownloadStarted = onDownloadStarted
                            )
                            pool.applySettingsIfNeeded(wv, cmd.tabId, currentSettings, currentTab.isDesktopSite, currentTab.isIncognito)
                            wv.loadUrl(recoverUrl)
                        }
                    }
                }

                is WebViewCommand.Stop -> pool.get(cmd.tabId)?.stopLoading()
                is WebViewCommand.GoBack -> pool.get(cmd.tabId)?.let { if (it.canGoBack()) it.goBack() }
                is WebViewCommand.GoForward -> pool.get(cmd.tabId)?.let { if (it.canGoForward()) it.goForward() }
                is WebViewCommand.ExtractSource -> {
                    val wv = pool.get(cmd.tabId)
                    if (wv == null) {
                        onDomBundleExtracted("", "", emptyList())
                    } else {
                        wv.evaluateJavascript(EXTRACT_FULL_BUNDLE_JS) { value ->
                            try {
                                val rawStr = if (value == null || value == "null") {
                                    ""
                                } else {
                                    JSONTokener(value).nextValue() as? String ?: value
                                }
                                val json = JSONObject(rawStr)
                                val html = json.optString("html")
                                val css = json.optString("css")
                                val bgArr = json.optJSONArray("bgUrls")
                                val bgUrls = buildList {
                                    if (bgArr != null) {
                                        for (i in 0 until bgArr.length()) {
                                            val item = bgArr.optString(i)
                                            if (item.isNotBlank()) add(item)
                                        }
                                    }
                                }
                                onDomBundleExtracted(html, css, bgUrls)
                            } catch (_: Exception) {
                                onDomBundleExtracted("", "", emptyList())
                            }
                        }
                    }
                }

                is WebViewCommand.FillCredential -> {
                    val wv = pool.get(cmd.tabId) ?: return@collect
                    val uJson = JSONObject.quote(cmd.username)
                    val pJson = JSONObject.quote(cmd.password)
                    val fillJs = """
                        (function() {
                          var uVal = $uJson;
                          var pVal = $pJson;
                          var userSelectors = ['input[autocomplete*="username" i]','input[autocomplete*="email" i]','input[type="email"]','input[name*="user" i]','input[name*="email" i]','input[type="text"]'];
                          if (uVal) {
                            for (var i = 0; i < userSelectors.length; i++) {
                              var el = document.querySelector(userSelectors[i]);
                              if (el && el.offsetParent !== null) {
                                el.value = uVal;
                                el.dispatchEvent(new Event('input', { bubbles: true }));
                                el.dispatchEvent(new Event('change', { bubbles: true }));
                                break;
                              }
                            }
                          }
                          var pwEl = document.querySelector('input[type="password"]');
                          if (pwEl) {
                            pwEl.value = pVal;
                            pwEl.dispatchEvent(new Event('input', { bubbles: true }));
                            pwEl.dispatchEvent(new Event('change', { bubbles: true }));
                          }
                        })();
                    """.trimIndent()
                    wv.evaluateJavascript(fillJs, null)
                }

                is WebViewCommand.ClearCache -> pool.get(cmd.tabId)?.clearCache(true)
                is WebViewCommand.DestroyTab -> pool.destroy(cmd.tabId)
            }
        }
    }

    // Keep settings applied live on active WebView
    LaunchedEffect(activeTab.id, activeTab.isDesktopSite, settings.javaScriptEnabled, settings.textZoom, settings.doNotTrack) {
        pool.setDesktopMode(activeTab.id, activeTab.isDesktopSite)
        pool.get(activeTab.id)?.let { wv ->
            pool.applySettingsIfNeeded(wv, activeTab.id, settings, activeTab.isDesktopSite, activeTab.isIncognito)
            val liveUrl = wv.url.orEmpty()
            if (UrlUtils.isSafeWebScheme(liveUrl)) {
                try {
                    wv.evaluateJavascript(
                        if (activeTab.isDesktopSite) DESKTOP_VIEWPORT_JS else MOBILE_VIEWPORT_JS,
                        null
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pool.destroyAll()
        }
    }

    return pool
}

class WebViewPool(private val context: Context) {
    private val map = mutableStateMapOf<String, WebView>()
    private val desktopModeByTab = mutableMapOf<String, Boolean>()
    private val lastInitialScaleByTab = mutableMapOf<String, Int>()
    val crashedUrls = mutableStateMapOf<String, String>()

    fun get(tabId: String): WebView? = map[tabId]

    fun setDesktopMode(tabId: String, isDesktopSite: Boolean) {
        desktopModeByTab[tabId] = isDesktopSite
    }

    fun clearCrash(tabId: String) {
        crashedUrls.remove(tabId)
    }

    fun applySettingsIfNeeded(
        webView: WebView,
        tabId: String,
        settings: BrowserSettings,
        isDesktopSite: Boolean,
        isIncognito: Boolean
    ) {
        val targetScale = if (isDesktopSite) 45 else 0
        val shouldUpdateScale = lastInitialScaleByTab[tabId] != targetScale
        applyWebSettings(webView, settings, isDesktopSite, isIncognito, updateInitialScale = shouldUpdateScale)
        if (shouldUpdateScale) {
            lastInitialScaleByTab[tabId] = targetScale
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreate(
        tabId: String,
        isIncognito: Boolean,
        settings: BrowserSettings,
        isDesktopSite: Boolean,
        onPageStarted: (String, String) -> Unit,
        onProgressChanged: (String, Int) -> Unit,
        onPageTitleChanged: (String, String) -> Unit,
        onPageFinished: (String, String, String, Boolean, Boolean) -> Unit,
        onNavigationChanged: (String, Boolean, Boolean) -> Unit,
        onPasswordCaptured: (String, String, String, String, String) -> Unit,
        onDownloadStarted: (String, String) -> Unit
    ): WebView {
        desktopModeByTab[tabId] = isDesktopSite
        map[tabId]?.let { return it }

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                } catch (_: Exception) {
                }
            }
            applySettingsIfNeeded(this, tabId, settings, isDesktopSite, isIncognito)

            addJavascriptInterface(
                AuroraPasswordBridge(tabId) { id, host, origin, user, pw ->
                    post { onPasswordCaptured(id, host, origin, user, pw) }
                },
                "AuroraPasswordBridge"
            )

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme == "http" || scheme == "https") {
                        return false
                    }
                    // Safely block file/content/javascript redirects from web pages
                    if (scheme == "tel" || scheme == "mailto" || scheme == "sms") {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Exception) {
                        }
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    if (map[tabId] !== view) return
                    if (!url.isNullOrBlank()) {
                        onPageStarted(tabId, url)
                    }
                    view?.let { onNavigationChanged(tabId, it.canGoBack(), it.canGoForward()) }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (map[tabId] !== view) return
                    val safeUrl = url.orEmpty()
                    val title = view?.title.orEmpty()
                    onPageFinished(
                        tabId,
                        safeUrl,
                        title,
                        view?.canGoBack() ?: false,
                        view?.canGoForward() ?: false
                    )
                    if (!isIncognito && UrlUtils.isSafeWebScheme(safeUrl)) {
                        try {
                            view?.evaluateJavascript(PASSWORD_OBSERVER_JS, null)
                        } catch (_: Exception) {
                        }
                    }
                    if (UrlUtils.isSafeWebScheme(safeUrl)) {
                        val isDesktopNow = desktopModeByTab[tabId] ?: isDesktopSite
                        try {
                            view?.evaluateJavascript(
                                if (isDesktopNow) DESKTOP_VIEWPORT_JS else MOBILE_VIEWPORT_JS,
                                null
                            )
                        } catch (_: Exception) {
                        }
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    if (view != null && map[tabId] === view) {
                        val failedUrl = try {
                            view.url.orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        crashedUrls[tabId] = failedUrl.ifBlank { "about:blank" }
                        map.remove(tabId)
                        lastInitialScaleByTab.remove(tabId)
                        try {
                            (view.parent as? ViewGroup)?.removeView(view)
                            view.destroy()
                        } catch (_: Exception) {
                        }
                        onProgressChanged(tabId, 100)
                    }
                    // Return true so Android keeps the app running instead of killing the process
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (map[tabId] !== view) return
                    onProgressChanged(tabId, newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (map[tabId] !== view) return
                    if (!title.isNullOrBlank()) {
                        onPageTitleChanged(tabId, title)
                    }
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                if (!UrlUtils.isSafeWebScheme(url)) return@setDownloadListener
                try {
                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                        setMimeType(mimetype)
                        addRequestHeader("User-Agent", userAgent)
                        setTitle(fileName)
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                    dm?.enqueue(request)
                    onDownloadStarted(fileName, url)
                } catch (_: Exception) {
                }
            }
        }
        map[tabId] = webView
        return webView
    }

    fun destroy(tabId: String) {
        desktopModeByTab.remove(tabId)
        lastInitialScaleByTab.remove(tabId)
        crashedUrls.remove(tabId)
        map.remove(tabId)?.let { wv ->
            try {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            } catch (_: Exception) {
            }
        }
    }

    fun destroyAll() {
        desktopModeByTab.clear()
        lastInitialScaleByTab.clear()
        crashedUrls.clear()
        map.values.forEach { wv ->
            try {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            } catch (_: Exception) {
            }
        }
        map.clear()
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun applyWebSettings(
    webView: WebView,
    settings: BrowserSettings,
    isDesktopSite: Boolean,
    isIncognito: Boolean,
    updateInitialScale: Boolean
) {
    webView.settings.apply {
        javaScriptEnabled = settings.javaScriptEnabled
        domStorageEnabled = !isIncognito
        databaseEnabled = !isIncognito
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        loadWithOverviewMode = true
        useWideViewPort = true
        textZoom = if (isDesktopSite) {
            (settings.textZoom * 0.68f).toInt().coerceIn(45, 100)
        } else {
            settings.textZoom
        }
        userAgentString = if (isDesktopSite) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
    }
    if (updateInitialScale) {
        webView.setInitialScale(if (isDesktopSite) 45 else 0)
    }
    try {
        CookieManager.getInstance().setAcceptCookie(!isIncognito)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
    } catch (_: Exception) {
    }
}

@Composable
fun WebBrowserScreen(
    activeTab: BrowserTab,
    tabCount: Int,
    settings: BrowserSettings,
    webViewPool: WebViewPool,
    isFindInPageOpen: Boolean,
    autofillCandidate: SavedCredential?,
    onSubmitUrl: (String) -> Unit,
    onGoHome: () -> Unit,
    onReloadOrStop: () -> Unit,
    onViewSource: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenChromeMenu: () -> Unit,
    onCloseFindInPage: () -> Unit,
    onApplyAutofill: (SavedCredential) -> Unit,
    onDismissAutofill: () -> Unit,
    onPageStarted: (String, String) -> Unit,
    onProgressChanged: (String, Int) -> Unit,
    onPageTitleChanged: (String, String) -> Unit,
    onPageFinished: (String, String, String, Boolean, Boolean) -> Unit,
    onNavigationChanged: (String, Boolean, Boolean) -> Unit,
    onPasswordCaptured: (String, String, String, String, String) -> Unit,
    onDownloadStarted: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuroraPalette.current
    val focusManager = LocalFocusManager.current
    var addressInput by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    var isEditingAddress by remember { mutableStateOf(false) }

    var findQuery by remember { mutableStateOf("") }
    var findActiveIndex by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    val crashedUrl = webViewPool.crashedUrls[activeTab.id]
    val activeWebView = if (crashedUrl == null) {
        webViewPool.get(activeTab.id) ?: webViewPool.getOrCreate(
            tabId = activeTab.id,
            isIncognito = activeTab.isIncognito,
            settings = settings,
            isDesktopSite = activeTab.isDesktopSite,
            onPageStarted = onPageStarted,
            onProgressChanged = onProgressChanged,
            onPageTitleChanged = onPageTitleChanged,
            onPageFinished = onPageFinished,
            onNavigationChanged = onNavigationChanged,
            onPasswordCaptured = onPasswordCaptured,
            onDownloadStarted = onDownloadStarted
        )
    } else null

    LaunchedEffect(isFindInPageOpen, activeWebView) {
        if (!isFindInPageOpen) {
            findQuery = ""
            findTotalMatches = 0
            findActiveIndex = 0
            try {
                activeWebView?.clearMatches()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(activeWebView) {
        activeWebView?.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            findActiveIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
            findTotalMatches = numberOfMatches
        }
    }

    val topBarBg = if (activeTab.isIncognito) IncognitoToolbar else MaterialTheme.colorScheme.surface
    val omniboxBg = if (activeTab.isIncognito) IncognitoSurface else palette.omniboxBg
    val accent = if (activeTab.isIncognito) IncognitoAccent else palette.accent
    val isSecure = UrlUtils.isSecureUrl(activeTab.url)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(topBarBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Chrome-style 56.dp Top Omnibox Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoHome,
                modifier = Modifier.testTag("toolbar_home_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    tint = if (activeTab.isIncognito) Color(0xFFE8EAED) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Address / Search Pill
            Surface(
                color = omniboxBg,
                shape = CircleShape,
                border = BorderStroke(
                    width = if (isEditingAddress) 1.6.dp else 0.dp,
                    color = if (isEditingAddress) accent else Color.Transparent
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeTab.isIncognito) {
                        IncognitoHatIcon(
                            color = Color(0xFFE8EAED),
                            modifier = Modifier.size(17.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isSecure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = stringResource(
                                if (isSecure) R.string.cd_security_secure else R.string.cd_security_insecure
                            ),
                            tint = if (isSecure) palette.statusOnline else palette.statusOffline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = if (isEditingAddress) {
                                addressInput
                            } else {
                                UrlUtils.extractDisplayHost(activeTab.url).ifBlank { activeTab.url }
                            },
                            onValueChange = { addressInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isEditingAddress) FontWeight.Normal else FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    isEditingAddress = false
                                    focusManager.clearFocus()
                                    onSubmitUrl(addressInput)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    isEditingAddress = focusState.isFocused
                                    if (focusState.isFocused) {
                                        addressInput = activeTab.url
                                    }
                                }
                                .testTag("omnibox_input")
                        )
                    }

                    if (isEditingAddress && addressInput.isNotEmpty()) {
                        IconButton(onClick = { addressInput = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.btn_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = onReloadOrStop) {
                            Icon(
                                imageVector = if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                contentDescription = stringResource(
                                    if (activeTab.isLoading) R.string.cd_stop else R.string.cd_reload
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Dedicated View Source button right in the toolbar as requested
            IconButton(
                onClick = onViewSource,
                modifier = Modifier.testTag("toolbar_view_source_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = stringResource(R.string.menu_view_source),
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Tab Count Switcher Button
            IconButton(
                onClick = onOpenTabs,
                modifier = Modifier.testTag("toolbar_tabs_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .border(1.7.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tabCount > 99) ":D" else tabCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Three-Dot Chrome Overflow Menu
            IconButton(
                onClick = onOpenChromeMenu,
                modifier = Modifier.testTag("toolbar_chrome_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.menu_more_options),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Loading progress bar
        if (activeTab.isLoading && activeTab.progress in 1..99) {
            LinearProgressIndicator(
                progress = { activeTab.progress / 100f },
                color = accent,
                trackColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        }

        // In-page Find bar
        AnimatedVisibility(visible = isFindInPageOpen) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (findQuery.isEmpty()) {
                            Text(
                                text = "Find in page…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = findQuery,
                            onValueChange = { q ->
                                findQuery = q
                                if (q.isNotEmpty()) {
                                    activeWebView?.findAllAsync(q)
                                } else {
                                    activeWebView?.clearMatches()
                                    findTotalMatches = 0
                                    findActiveIndex = 0
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("find_in_page_input")
                        )
                    }
                    Text(
                        text = "$findActiveIndex/$findTotalMatches",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IconButton(onClick = { activeWebView?.findNext(false) }) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Previous match"
                        )
                    }
                    IconButton(onClick = { activeWebView?.findNext(true) }) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Next match"
                        )
                    }
                    IconButton(onClick = onCloseFindInPage) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.btn_close)
                        )
                    }
                }
            }
        }

        // Autofill Suggestion Bar (when visiting a site with saved login)
        AnimatedVisibility(visible = autofillCandidate != null) {
            if (autofillCandidate != null) {
                Surface(
                    color = palette.accent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApplyAutofill(autofillCandidate) }
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("autofill_suggestion_bar"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.pw_autofill_chip)}: ${autofillCandidate.username.ifBlank { autofillCandidate.host }}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissAutofill) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.btn_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Active WebView Container with authentic Chrome Pull-to-Refresh gesture!
        val density = LocalDensity.current
        val triggerDistancePx = with(density) { 88.dp.toPx() }
        var pullOffsetPx by remember { mutableFloatStateOf(0f) }
        var isRefreshingPull by remember { mutableStateOf(false) }

        LaunchedEffect(activeTab.isLoading) {
            if (!activeTab.isLoading && isRefreshingPull) {
                isRefreshingPull = false
                pullOffsetPx = 0f
            }
        }

        val pullProgress = (pullOffsetPx / triggerDistancePx).coerceIn(0f, 1f)
        val infiniteTransition = rememberInfiniteTransition(label = "chrome_ptr_spin")
        val spinAngle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ptr_spin"
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (crashedUrl != null || activeWebView == null) {
                // Chrome-style crash recovery card when WebView renderer stops unexpectedly
                val targetReloadUrl = crashedUrl.orEmpty()
                    .takeIf { it.isNotBlank() && it != "about:blank" }
                    ?: activeTab.url
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (activeTab.isIncognito) IncognitoBg else MaterialTheme.colorScheme.background)
                        .padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (activeTab.isIncognito) IncognitoAccent else palette.statusOffline,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.renderer_crash_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.renderer_crash_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            webViewPool.clearCrash(activeTab.id)
                            if (targetReloadUrl.isNotBlank()) {
                                onSubmitUrl(targetReloadUrl)
                            } else {
                                onGoHome()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("renderer_crash_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.renderer_crash_reload))
                    }
                }
            } else {
                val latestWebView by rememberUpdatedState(activeWebView)
                AndroidView(
                    factory = { ctx ->
                        ChromePullRefreshFrame(
                            context = ctx,
                            getWebView = { latestWebView },
                            maxPullPx = triggerDistancePx * 1.45f,
                            triggerPx = triggerDistancePx,
                            onPullDelta = { delta ->
                                if (!isRefreshingPull) {
                                    pullOffsetPx = delta
                                }
                            },
                            onTriggerRefresh = {
                                isRefreshingPull = true
                                pullOffsetPx = triggerDistancePx * 0.72f
                                try {
                                    latestWebView.reload()
                                } catch (_: Exception) {
                                    isRefreshingPull = false
                                    pullOffsetPx = 0f
                                }
                            }
                        ).apply {
                            (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                            addView(activeWebView)
                        }
                    },
                    update = { container ->
                        val current = if (container.childCount > 0) container.getChildAt(0) else null
                        if (current !== activeWebView) {
                            container.removeAllViews()
                            (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                            container.addView(activeWebView)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Floating Chrome circular pull-to-refresh indicator
            if (pullOffsetPx > 6f || isRefreshingPull) {
                val indicatorOffsetY = (pullOffsetPx * 0.85f).coerceAtLeast(with(density) { 12.dp.toPx() })
                Surface(
                    color = if (activeTab.isIncognito || palette.isDark) Color(0xFF303134) else Color.White,
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    border = BorderStroke(
                        1.dp,
                        if (activeTab.isIncognito || palette.isDark) Color(0xFF3C4043) else Color(0xFFE0E0E0)
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, (indicatorOffsetY - with(density) { 36.dp.toPx() }).roundToInt()) }
                        .size(44.dp)
                        .alpha(if (isRefreshingPull) 1f else pullProgress.coerceIn(0.25f, 1f))
                        .testTag("chrome_pull_refresh_spinner")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            tint = if (pullProgress >= 1f || isRefreshingPull) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(24.dp)
                                .rotate(if (isRefreshingPull) spinAngle else pullProgress * 300f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lightweight native touch interceptor wrapping WebView so Chrome-style pull-to-refresh
 * triggers ONLY when the webpage is scrolled to the very top (scrollY == 0), keeping normal
 * page scrolling 100% fluid and conflict-free.
 */
private class ChromePullRefreshFrame(
    context: Context,
    private val getWebView: () -> WebView,
    private val maxPullPx: Float,
    private val triggerPx: Float,
    private val onPullDelta: (Float) -> Unit,
    private val onTriggerRefresh: () -> Unit
) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var startY = 0f
    private var isDragging = false
    private var currentPull = 0f

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val wv = getWebView()
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = ev.rawY
                isDragging = false
                currentPull = 0f
            }

            MotionEvent.ACTION_MOVE -> {
                val dy = ev.rawY - startY
                if (dy > touchSlop * 1.4f && wv.scrollY == 0) {
                    isDragging = true
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isDragging) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dy = (ev.rawY - startY).coerceAtLeast(0f)
                currentPull = (dy * 0.55f).coerceIn(0f, maxPullPx)
                onPullDelta(currentPull)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val shouldRefresh = currentPull >= triggerPx
                isDragging = false
                currentPull = 0f
                if (shouldRefresh) {
                    onTriggerRefresh()
                } else {
                    onPullDelta(0f)
                }
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}
