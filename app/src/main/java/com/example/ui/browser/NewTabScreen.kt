package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ShortcutItem
import com.example.model.BrowserSettings
import com.example.model.SearchEngine
import com.example.ui.theme.BrandFacebook
import com.example.ui.theme.BrandGitHubDark
import com.example.ui.theme.BrandGitHubLight
import com.example.ui.theme.BrandGoogle
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandWhatsApp
import com.example.ui.theme.BrandYouTube
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.GoogleGreen
import com.example.ui.theme.GoogleRed
import com.example.ui.theme.GoogleYellow
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.IncognitoBg
import com.example.ui.theme.IncognitoBorder
import com.example.ui.theme.IncognitoCard
import com.example.ui.theme.IncognitoSurface
import com.example.ui.theme.IncognitoTextPrimary
import com.example.ui.theme.IncognitoTextSecondary
import com.example.ui.theme.IncognitoToolbar
import com.example.ui.theme.LocalAuroraPalette
import com.example.util.UrlUtils
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewTabScreen(
    isOnline: Boolean,
    isIncognito: Boolean,
    isDesktopSite: Boolean,
    tabCount: Int,
    incognitoHistoryCount: Int,
    settings: BrowserSettings,
    shortcuts: List<ShortcutItem>,
    onSearch: (String, SearchEngine) -> Unit,
    onShortcutClick: (String) -> Unit,
    onAddShortcut: (String, String) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    onOpenIncognitoHistory: () -> Unit,
    onCloseAllIncognito: () -> Unit,
    onOpenViewSource: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenChromeMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuroraPalette.current
    var omniboxText by remember(isIncognito) { mutableStateOf("") }
    var ntpSearchText by remember(isIncognito) { mutableStateOf("") }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val pageBg = if (isIncognito) IncognitoBg else palette.bgTop
    val toolbarBg = if (isIncognito) IncognitoToolbar else MaterialTheme.colorScheme.surface
    val omniboxBg = if (isIncognito) IncognitoSurface else palette.omniboxBg
    val primaryText = if (isIncognito) IncognitoTextPrimary else palette.textPrimary
    val secondaryText = if (isIncognito) IncognitoTextSecondary else palette.textSecondary
    val borderCol = if (isIncognito) IncognitoBorder else palette.glassBorder
    val accent = if (isIncognito) IncognitoAccent else palette.accent
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Authentic 56.dp Sticky Chrome Top Toolbar
        Surface(color = toolbarBg) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { /* Already on home */ }) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = stringResource(R.string.cd_home),
                            tint = secondaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Omnibox Pill
                    Surface(
                        color = omniboxBg,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isIncognito) {
                                IncognitoHatIcon(
                                    color = IncognitoTextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "G",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    ),
                                    color = GoogleBlue
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (omniboxText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.chrome_search_hint),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = omniboxText,
                                    onValueChange = { omniboxText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = primaryText,
                                        fontSize = 15.sp
                                    ),
                                    cursorBrush = SolidColor(accent),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (omniboxText.isNotBlank()) {
                                                onSearch(omniboxText, settings.searchEngine)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_omnibox_input")
                                )
                            }

                            IconButton(
                                onClick = onOpenViewSource,
                                modifier = Modifier.testTag("home_view_source_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = stringResource(R.string.menu_view_source),
                                    tint = accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Square Tab Switcher Count Box
                    IconButton(
                        onClick = onOpenTabs,
                        modifier = Modifier.testTag("new_tab_tabs_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .border(
                                    width = 1.9.dp,
                                    color = if (isIncognito) IncognitoTextPrimary else secondaryText,
                                    shape = RoundedCornerShape(4.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tabCount > 99) ":D" else tabCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = if (isIncognito) IncognitoTextPrimary else secondaryText
                            )
                        }
                    }

                    // Chrome Three-Dot Overflow Menu
                    IconButton(
                        onClick = onOpenChromeMenu,
                        modifier = Modifier.testTag("chrome_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.menu_more_options),
                            tint = secondaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (scrollState.value > 0) {
                    HorizontalDivider(color = borderCol)
                }
            }
        }

        // Scrollable Body with Chrome-style Pull-to-Refresh
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                coroutineScope.launch {
                    delay(550L)
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isIncognito) {
                IncognitoNewTabContent(
                    incognitoHistoryCount = incognitoHistoryCount,
                    onOpenIncognitoHistory = onOpenIncognitoHistory,
                    onCloseAllIncognito = onCloseAllIncognito
                )
            } else {
                // Offline indicator pill (only shown if offline)
                if (!isOnline) {
                    Surface(
                        color = palette.statusOffline.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.status_offline_mode),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Google Hero Wordmark + NTP Search Bar (compact when Desktop site is toggled ON)
                Spacer(modifier = Modifier.height(if (isDesktopSite) 14.dp else 44.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = GoogleBlue)) { append("G") }
                        withStyle(SpanStyle(color = GoogleRed)) { append("o") }
                        withStyle(SpanStyle(color = GoogleYellow)) { append("o") }
                        withStyle(SpanStyle(color = GoogleBlue)) { append("g") }
                        withStyle(SpanStyle(color = GoogleGreen)) { append("l") }
                        withStyle(SpanStyle(color = GoogleRed)) { append("e") }
                    },
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (isDesktopSite) 34.sp else 50.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.5).sp
                    )
                )
                Spacer(modifier = Modifier.height(if (isDesktopSite) 14.dp else 26.dp))

                // Big Rounded Chrome NTP Search Bar
                Surface(
                    color = omniboxBg,
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isDesktopSite) 640.dp else 560.dp)
                        .height(if (isDesktopSite) 42.dp else 52.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 20.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (ntpSearchText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.chrome_search_hint),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = if (isDesktopSite) 13.5.sp else 16.sp
                                    ),
                                    color = secondaryText
                                )
                            }
                            BasicTextField(
                                value = ntpSearchText,
                                onValueChange = { ntpSearchText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = primaryText,
                                    fontSize = if (isDesktopSite) 13.5.sp else 16.sp
                                ),
                                cursorBrush = SolidColor(accent),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (ntpSearchText.isNotBlank()) {
                                            onSearch(ntpSearchText, settings.searchEngine)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_search_input")
                            )
                        }

                        IconButton(
                            onClick = {
                                if (ntpSearchText.isNotBlank()) {
                                    onSearch(ntpSearchText, settings.searchEngine)
                                }
                            },
                            modifier = Modifier.testTag("home_search_submit")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.search_action),
                                tint = secondaryText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isDesktopSite) 20.dp else 32.dp))

                // Most Visited Shortcuts Grid (tighter desktop columns when Desktop site is ON)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isDesktopSite) 640.dp else 560.dp),
                    maxItemsInEachRow = if (isDesktopSite) 6 else 4,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(if (isDesktopSite) 10.dp else 18.dp)
                ) {
                    shortcuts.forEach { item ->
                        ChromeShortcutItem(
                            item = item,
                            compact = isDesktopSite,
                            onClick = { onShortcutClick(item.url) },
                            onRemove = { onDeleteShortcut(item.id) }
                        )
                    }

                    // Add Shortcut Circular Slot
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(if (isDesktopSite) 60.dp else 76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAddShortcutDialog = true }
                            .padding(vertical = 4.dp)
                            .testTag("add_shortcut_tile")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isDesktopSite) 46.dp else 56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isDesktopSite) 38.dp else 48.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.add_new_shortcut),
                                    tint = primaryText,
                                    modifier = Modifier.size(if (isDesktopSite) 18.dp else 22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.add_new_shortcut),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = if (isDesktopSite) 10.sp else 11.5.sp
                            ),
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onSave = { name, url ->
                onAddShortcut(name, url)
                showAddShortcutDialog = false
            }
        )
    }
}

@Composable
private fun ChromeShortcutItem(
    item: ShortcutItem,
    compact: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalAuroraPalette.current
    val (badgeIcon, badgeColor, labelChar) = remember(item.iconKey, item.name, palette.isDark) {
        when (item.iconKey) {
            "google" -> Triple(null, BrandGoogle, "G")
            "youtube" -> Triple(Icons.Filled.PlayArrow, BrandYouTube, "")
            "whatsapp" -> Triple(Icons.Filled.Forum, BrandWhatsApp, "")
            "facebook" -> Triple(null, BrandFacebook, "f")
            "github" -> Triple(Icons.Filled.Code, if (palette.isDark) BrandGitHubDark else BrandGitHubLight, "")
            "wiki" -> Triple(Icons.Filled.MenuBook, palette.textPrimary, "")
            "server" -> Triple(Icons.Filled.Dns, BrandIndigo, "")
            else -> Triple(Icons.Filled.Public, palette.accent, item.name.take(1).uppercase(Locale.US))
        }
    }

    val outerBoxSize = if (compact) 48.dp else 60.dp
    val circleSize = if (compact) 38.dp else 48.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(if (compact) 60.dp else 76.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("shortcut_tile_${item.name.lowercase(Locale.US)}")
    ) {
        Box(modifier = Modifier.size(outerBoxSize)) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (badgeIcon != null) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = item.name,
                        tint = badgeColor,
                        modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                    )
                } else {
                    Text(
                        text = labelChar,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 16.sp else 20.sp
                        ),
                        color = badgeColor
                    )
                }
            }

            // Small neat remove badge pinned cleanly outside the top-right edge of the icon circle
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .size(20.dp)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.bgTop)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(palette.textSecondary.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_remove_shortcut),
                        tint = Color.White,
                        modifier = Modifier.size(9.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (compact) 10.sp else 11.5.sp
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun IncognitoNewTabContent(
    incognitoHistoryCount: Int,
    onOpenIncognitoHistory: () -> Unit,
    onCloseAllIncognito: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 8.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IncognitoHatIcon(
            color = IncognitoTextPrimary,
            modifier = Modifier.size(84.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.incognito_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp
            ),
            color = IncognitoTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Now you can browse privately, and other people who use this device won’t see your activity. Pages visited here stay in a separate temporary Incognito history.",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
            color = IncognitoTextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Two-column info card matching Chrome's Incognito NTP
        Surface(
            color = IncognitoCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, IncognitoBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Browser won’t save:",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = IncognitoTextPrimary
                )
                Text(
                    text = "• Your browsing history after Incognito closes\n• Cookies and site data\n• Information entered in forms & passwords",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = Color(0xFFBDC1C6)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your activity might still be visible to:",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = IncognitoTextPrimary
                )
                Text(
                    text = "• Websites you visit\n• Your employer or school\n• Your internet service provider",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = Color(0xFFBDC1C6)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Isolated Incognito Session History Box
        Surface(
            color = IncognitoAccent.copy(alpha = 0.09f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, IncognitoAccent.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (incognitoHistoryCount == 0) {
                        "Temporary Incognito history is empty. Sites you visit here stay completely separate from your main history and auto-erase when you close Incognito or close the app."
                    } else {
                        "$incognitoHistoryCount page(s) in this temporary Incognito session. Closing all Incognito tabs or the app will erase them automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                    color = IncognitoTextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenIncognitoHistory,
                        border = BorderStroke(1.dp, IncognitoAccent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = IncognitoAccent),
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("History ($incognitoHistoryCount)", maxLines = 1)
                    }
                    Button(
                        onClick = onCloseAllIncognito,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IncognitoSurface,
                            contentColor = IncognitoTextPrimary
                        ),
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exit & Erase", maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Custom drawn authentic Chrome Incognito hat & glasses icon.
 */
@Composable
fun IncognitoHatIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Hat crown
        val hatPath = Path().apply {
            moveTo(w * 0.22f, h * 0.44f)
            lineTo(w * 0.34f, h * 0.14f)
            lineTo(w * 0.50f, h * 0.20f)
            lineTo(w * 0.66f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.44f)
            close()
        }
        drawPath(hatPath, color = color)
        // Hat brim
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.06f, h * 0.44f),
            size = Size(w * 0.88f, h * 0.085f),
            cornerRadius = CornerRadius(h * 0.04f, h * 0.04f)
        )
        // Glasses lenses
        val stroke = w * 0.06f
        val r = w * 0.155f
        val cy = h * 0.73f
        drawCircle(color = color, radius = r, center = Offset(w * 0.30f, cy), style = Stroke(stroke))
        drawCircle(color = color, radius = r, center = Offset(w * 0.70f, cy), style = Stroke(stroke))
        // Glasses bridge
        drawLine(
            color = color,
            start = Offset(w * 0.455f, cy),
            end = Offset(w * 0.545f, cy),
            strokeWidth = stroke
        )
    }
}

@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val palette = LocalAuroraPalette.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val errorEmpty = stringResource(R.string.shortcut_error_empty)
    val errorInvalid = stringResource(R.string.shortcut_error_invalid)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.add_shortcut_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(20)
                        error = null
                    },
                    label = { Text(stringResource(R.string.shortcut_name_label)) },
                    placeholder = { Text(stringResource(R.string.shortcut_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.shortcut_url_label)) },
                    placeholder = { Text(stringResource(R.string.shortcut_url_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_url_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty() || url.trim().isEmpty()) {
                        error = errorEmpty
                        return@Button
                    }
                    val normalized = UrlUtils.normalizeShortcutUrl(url)
                    if (normalized == null) {
                        error = errorInvalid
                        return@Button
                    }
                    onSave(trimmedName, normalized)
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier.testTag("shortcut_save_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}
