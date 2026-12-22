package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.BrowserTab
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.IncognitoBorder
import com.example.ui.theme.IncognitoTextPrimary
import com.example.ui.theme.IncognitoTextSecondary
import com.example.ui.theme.IncognitoToolbar
import com.example.ui.theme.LocalAuroraPalette

/**
 * Authentic Chrome-style Three-Dot overflow menu supporting both Light/Dark
 * and isolated Incognito color tokens properly.
 */
@Composable
fun ChromeMenuOverlay(
    visible: Boolean,
    activeTab: BrowserTab,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenDownloads: () -> Unit,
    onReload: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPasswords: () -> Unit,
    onViewSource: () -> Unit,
    onFindInPage: () -> Unit,
    onShare: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (!visible) return
    val palette = LocalAuroraPalette.current
    val isIncognito = activeTab.isIncognito

    val menuSurface = if (isIncognito) IncognitoToolbar else MaterialTheme.colorScheme.surface
    val primaryText = if (isIncognito) IncognitoTextPrimary else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isIncognito) IncognitoTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = if (isIncognito) IncognitoBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val accent = if (isIncognito) IncognitoAccent else palette.accent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
                .clickable(onClick = onDismiss)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp, end = 8.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            Surface(
                color = menuSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, dividerColor),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .width(276.dp)
                    .clickable(enabled = false, onClick = {})
                    .testTag("chrome_overflow_menu")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    // Chrome Quick Action Icon Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onBack()
                            },
                            enabled = activeTab.canGoBack || !activeTab.isNewTab
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = if (activeTab.canGoBack || !activeTab.isNewTab) {
                                    primaryText
                                } else {
                                    primaryText.copy(alpha = 0.3f)
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                onDismiss()
                                onForward()
                            },
                            enabled = activeTab.canGoForward
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.cd_forward),
                                tint = if (activeTab.canGoForward) primaryText else primaryText.copy(alpha = 0.3f)
                            )
                        }
                        IconButton(
                            onClick = {
                                onDismiss()
                                onToggleBookmark()
                            },
                            enabled = !activeTab.isNewTab
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = when {
                                    activeTab.isNewTab -> primaryText.copy(alpha = 0.3f)
                                    isBookmarked -> accent
                                    else -> primaryText
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenDownloads()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = stringResource(R.string.cd_download),
                                tint = primaryText
                            )
                        }
                        IconButton(
                            onClick = {
                                onDismiss()
                                onReload()
                            },
                            enabled = !activeTab.isNewTab
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_reload),
                                tint = if (!activeTab.isNewTab) primaryText else primaryText.copy(alpha = 0.3f)
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))

                    ChromeMenuRow(
                        icon = Icons.Filled.AddBox,
                        label = stringResource(R.string.menu_new_tab),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_new_tab",
                        onClick = {
                            onDismiss()
                            onNewTab()
                        }
                    )
                    ChromeMenuRow(
                        icon = Icons.Filled.VisibilityOff,
                        label = stringResource(R.string.menu_new_incognito),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_new_incognito",
                        onClick = {
                            onDismiss()
                            onNewIncognitoTab()
                        }
                    )

                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))

                    ChromeMenuRow(
                        icon = Icons.Filled.History,
                        label = if (isIncognito) {
                            stringResource(R.string.incognito_history_title)
                        } else {
                            stringResource(R.string.menu_history)
                        },
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_history",
                        onClick = {
                            onDismiss()
                            onOpenHistory()
                        }
                    )
                    ChromeMenuRow(
                        icon = Icons.Filled.Bookmarks,
                        label = stringResource(R.string.menu_bookmarks),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_bookmarks",
                        onClick = {
                            onDismiss()
                            onOpenBookmarks()
                        }
                    )
                    ChromeMenuRow(
                        icon = Icons.Filled.Download,
                        label = stringResource(R.string.menu_downloads),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_downloads",
                        onClick = {
                            onDismiss()
                            onOpenDownloads()
                        }
                    )
                    ChromeMenuRow(
                        icon = Icons.Filled.Key,
                        label = stringResource(R.string.menu_passwords),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_passwords",
                        onClick = {
                            onDismiss()
                            onOpenPasswords()
                        }
                    )

                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))

                    // Highlighted View Source button
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onViewSource()
                            }
                            .testTag("menu_view_source")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = stringResource(R.string.menu_view_source),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "HTML",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isIncognito || palette.isDark) Color(0xFF202124) else Color.White
                                )
                            }
                        }
                    }

                    ChromeMenuRow(
                        icon = Icons.Filled.FindInPage,
                        label = stringResource(R.string.menu_find_in_page),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        enabled = !activeTab.isNewTab,
                        testTag = "menu_find_in_page",
                        onClick = {
                            onDismiss()
                            onFindInPage()
                        }
                    )
                    ChromeMenuRow(
                        icon = Icons.Filled.Share,
                        label = stringResource(R.string.menu_share),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        enabled = !activeTab.isNewTab,
                        testTag = "menu_share",
                        onClick = {
                            onDismiss()
                            onShare()
                        }
                    )

                    // Desktop Site checkbox row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onToggleDesktopSite()
                            }
                            .padding(start = 18.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("menu_desktop_site"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DesktopWindows,
                            contentDescription = null,
                            tint = secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(R.string.menu_desktop_site),
                            style = MaterialTheme.typography.bodyLarge,
                            color = primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = activeTab.isDesktopSite,
                            onCheckedChange = {
                                onDismiss()
                                onToggleDesktopSite()
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = accent,
                                uncheckedColor = secondaryText,
                                checkmarkColor = if (isIncognito || palette.isDark) Color(0xFF202124) else Color.White
                            )
                        )
                    }

                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))

                    ChromeMenuRow(
                        icon = Icons.Filled.Settings,
                        label = stringResource(R.string.menu_settings),
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        testTag = "menu_settings",
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromeMenuRow(
    icon: ImageVector,
    label: String,
    primaryText: Color,
    secondaryText: Color,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) secondaryText else secondaryText.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) primaryText else primaryText.copy(alpha = 0.38f)
        )
    }
}
