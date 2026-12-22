package com.example.ui.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PageAssetLink
import com.example.model.SourceMode
import com.example.model.ViewSourceState
import com.example.ui.theme.AuroraPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAuroraPalette
import com.example.util.UrlUtils

private val HTML_TOKEN_REGEX = Regex(
    "(<!--.*?-->)|(<!DOCTYPE[^>]*>)|(</?[a-zA-Z0-9:-]+)|(\\s[a-zA-Z0-9:-]+)(?==)|(\"[^\"]*\"|'[^']*')|(/?\\s*>)",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)

private val LINK_REGEX = Regex("<a\\b[^>]*href=[\"']([^\"'#]+)[\"']", RegexOption.IGNORE_CASE)
private val SCRIPT_REGEX = Regex("<script\\b[^>]*src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val CSS_REGEX = Regex("<link\\b[^>]*href=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val IMG_REGEX = Regex("<img\\b[^>]*src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

@Composable
fun ViewSourceScreen(
    state: ViewSourceState,
    onModeChange: (SourceMode) -> Unit,
    onDownloadSource: (pageUrl: String, htmlContent: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val palette = LocalAuroraPalette.current
    var wrapLines by remember { mutableStateOf(true) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val sourceCode = state.activeSource
    val lines = remember(sourceCode) {
        if (sourceCode.isEmpty()) emptyList() else sourceCode.split("\n")
    }
    val extractedAssets = remember(sourceCode, state.extractedBgUrls) {
        buildList {
            state.extractedBgUrls.forEach { bg ->
                add(PageAssetLink("BG", bg))
            }
            if (sourceCode.isNotBlank()) {
                extractPageAssets(sourceCode).forEach { item ->
                    if (none { it.url == item.url && it.type == item.type }) add(item)
                }
            }
        }
    }
    val matchCount = remember(sourceCode, searchQuery) {
        if (searchQuery.isBlank() || sourceCode.isBlank()) 0
        else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(sourceCode).count()
    }
    val copiedMessage = stringResource(R.string.view_source_copied)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (palette.isDark) Color(0xFF171717) else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("source_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.view_source_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1
                        )
                        if (state.targetUrl.isNotBlank()) {
                            Text(
                                text = UrlUtils.extractDisplayHost(state.targetUrl).ifBlank { state.targetUrl },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { searchOpen = !searchOpen },
                        modifier = Modifier.testTag("source_search_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.menu_find_in_page)
                        )
                    }

                    IconButton(
                        onClick = { wrapLines = !wrapLines },
                        modifier = Modifier.testTag("source_wrap_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.WrapText,
                            contentDescription = stringResource(R.string.view_source_wrap),
                            tint = if (wrapLines) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            if (sourceCode.isNotBlank()) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Source: ${state.targetUrl}")
                                    putExtra(Intent.EXTRA_TEXT, sourceCode)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share HTML Source"))
                            }
                        },
                        enabled = sourceCode.isNotBlank(),
                        modifier = Modifier.testTag("source_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.cd_share)
                        )
                    }
                }

                // Search bar inside source code
                if (searchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.view_source_search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("source_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Text(
                                text = "$matchCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.btn_close),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Primary Actions Row: Copy ALL Code + Download .html file!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = palette.accent,
                        shape = CircleShape,
                        onClick = {
                            if (sourceCode.isNotBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("HTML Source Code", sourceCode))
                                onNotify(copiedMessage)
                            }
                        },
                        enabled = sourceCode.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("source_copy_all_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = if (palette.isDark) Color(0xFF202124) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.view_source_copy_all),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (palette.isDark) Color(0xFF202124) else Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onDownloadSource(state.targetUrl, sourceCode) },
                        enabled = sourceCode.isNotBlank(),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("source_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.view_source_download),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1
                        )
                    }
                }

                // Mode Switcher Chips: Full + BG | Rendered DOM | Raw HTML | Links & Assets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.mode == SourceMode.FULL_BUNDLE,
                        onClick = { onModeChange(SourceMode.FULL_BUNDLE) },
                        label = { Text(stringResource(R.string.view_source_bundle)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.18f),
                            selectedLabelColor = palette.accent
                        )
                    )
                    FilterChip(
                        selected = state.mode == SourceMode.RENDERED_DOM,
                        onClick = { onModeChange(SourceMode.RENDERED_DOM) },
                        label = { Text(stringResource(R.string.view_source_dom)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.18f),
                            selectedLabelColor = palette.accent
                        )
                    )
                    FilterChip(
                        selected = state.mode == SourceMode.RAW_HTML,
                        onClick = { onModeChange(SourceMode.RAW_HTML) },
                        label = { Text(stringResource(R.string.view_source_raw)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.18f),
                            selectedLabelColor = palette.accent
                        )
                    )
                    FilterChip(
                        selected = state.mode == SourceMode.LINKS_ASSETS,
                        onClick = { onModeChange(SourceMode.LINKS_ASSETS) },
                        label = { Text("${stringResource(R.string.view_source_assets)} (${extractedAssets.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.18f),
                            selectedLabelColor = palette.accent
                        )
                    )
                }

                if (lines.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${lines.size} lines • ${sourceCode.length} chars • ${state.extractedBgUrls.size} bg",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when (state.mode) {
                                SourceMode.FULL_BUNDLE -> "HTML + CSS + BG"
                                SourceMode.RENDERED_DOM -> "DOM"
                                SourceMode.RAW_HTML -> "RAW SERVER"
                                SourceMode.LINKS_ASSETS -> "INSPECTOR"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }

        // Body
        when {
            state.isLoading && sourceCode.isBlank() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.accent)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.view_source_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            sourceCode.isBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = state.errorMessage ?: stringResource(R.string.view_source_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            state.mode == SourceMode.LINKS_ASSETS -> {
                val filteredAssets = remember(extractedAssets, searchQuery) {
                    if (searchQuery.isBlank()) extractedAssets
                    else extractedAssets.filter {
                        it.url.contains(searchQuery, ignoreCase = true) ||
                            it.type.contains(searchQuery, ignoreCase = true)
                    }
                }
                if (filteredAssets.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No links or asset references found in this page.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredAssets) { asset ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (UrlUtils.isSafeWebScheme(asset.url)) {
                                            onOpenUrl(asset.url)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = asset.type,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = palette.accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = asset.url,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText(asset.type, asset.url))
                                            onNotify("Copied ${asset.type} URL")
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val hScroll = rememberScrollState()
                val gutterWidth = when {
                    lines.size >= 10000 -> 50.dp
                    lines.size >= 1000 -> 44.dp
                    else -> 36.dp
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!wrapLines) Modifier.horizontalScroll(hScroll) else Modifier)
                        .padding(vertical = 8.dp)
                ) {
                    itemsIndexed(lines, key = { idx, _ -> idx }) { index, rawLine ->
                        val annotated = remember(rawLine, searchQuery, palette.isDark, palette.accent) {
                            highlightHtmlLine(rawLine, searchQuery, palette)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(gutterWidth)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                ),
                                softWrap = wrapLines,
                                modifier = if (wrapLines) Modifier.weight(1f) else Modifier
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun extractPageAssets(html: String): List<PageAssetLink> {
    val results = LinkedHashSet<PageAssetLink>()
    CSS_REGEX.findAll(html).take(120).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.isNotEmpty() && !url.startsWith("data:")) results.add(PageAssetLink("CSS", url))
    }
    SCRIPT_REGEX.findAll(html).take(120).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.isNotEmpty() && !url.startsWith("data:")) results.add(PageAssetLink("JS", url))
    }
    IMG_REGEX.findAll(html).take(120).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.isNotEmpty() && !url.startsWith("data:")) results.add(PageAssetLink("IMG", url))
    }
    LINK_REGEX.findAll(html).take(180).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.isNotEmpty() && !url.startsWith("javascript:")) results.add(PageAssetLink("LINK", url))
    }
    return results.toList()
}

private fun highlightHtmlLine(
    line: String,
    searchQuery: String,
    palette: AuroraPalette
): AnnotatedString = buildAnnotatedString {
    append(line)
    addStyle(SpanStyle(color = palette.syntaxText), 0, line.length)

    if (line.length <= 2000) {
        HTML_TOKEN_REGEX.findAll(line).forEach { match ->
            val color = when {
                match.groups[1] != null -> palette.syntaxComment
                match.groups[2] != null -> palette.syntaxDoctype
                match.groups[3] != null -> palette.syntaxTag
                match.groups[4] != null -> palette.syntaxAttr
                match.groups[5] != null -> palette.syntaxValue
                match.groups[6] != null -> palette.syntaxTag
                else -> palette.syntaxText
            }
            addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
        }
    }

    if (searchQuery.isNotBlank()) {
        Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(line).forEach { match ->
            addStyle(
                SpanStyle(
                    background = palette.accent.copy(alpha = 0.45f),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                match.range.first,
                match.range.last + 1
            )
        }
    }
}
