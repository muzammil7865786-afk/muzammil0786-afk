package com.example.data

import kotlinx.coroutines.flow.Flow

class BrowserRepository(private val dao: BrowserDao) {
    val history: Flow<List<HistoryItem>> = dao.observeHistory()
    val bookmarks: Flow<List<BookmarkItem>> = dao.observeBookmarks()
    val shortcuts: Flow<List<ShortcutItem>> = dao.observeShortcuts()
    val downloads: Flow<List<DownloadItem>> = dao.observeDownloads()

    suspend fun ensureDefaultShortcuts() {
        if (dao.countShortcuts() == 0) {
            dao.insertShortcuts(
                listOf(
                    ShortcutItem(name = "Google", url = "https://www.google.com", iconKey = "google", sortOrder = 0),
                    ShortcutItem(name = "YouTube", url = "https://www.youtube.com", iconKey = "youtube", sortOrder = 1),
                    ShortcutItem(name = "WhatsApp", url = "https://web.whatsapp.com", iconKey = "whatsapp", sortOrder = 2),
                    ShortcutItem(name = "Facebook", url = "https://www.facebook.com", iconKey = "facebook", sortOrder = 3),
                    ShortcutItem(name = "GitHub", url = "https://github.com", iconKey = "github", sortOrder = 4),
                    ShortcutItem(name = "Wikipedia", url = "https://www.wikipedia.org", iconKey = "wiki", sortOrder = 5),
                    ShortcutItem(name = "InfinityFree", url = "https://www.infinityfree.com", iconKey = "server", sortOrder = 6)
                )
            )
        }
    }

    suspend fun addHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("view-source:")) return
        dao.insertHistory(
            HistoryItem(
                title = title.ifBlank { url },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistory(id: Long) = dao.deleteHistoryById(id)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun toggleBookmark(title: String, url: String): Boolean {
        if (url.isBlank()) return false
        val existing = dao.findBookmarkByUrl(url)
        return if (existing != null) {
            dao.deleteBookmarkByUrl(url)
            false
        } else {
            dao.insertBookmark(
                BookmarkItem(
                    title = title.ifBlank { url },
                    url = url
                )
            )
            true
        }
    }

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmarkById(id)

    suspend fun addShortcut(name: String, url: String) {
        dao.insertShortcut(
            ShortcutItem(
                name = name.trim().take(20),
                url = url.trim(),
                iconKey = "",
                sortOrder = 100
            )
        )
    }

    suspend fun deleteShortcut(id: Long) = dao.deleteShortcutById(id)

    suspend fun addDownload(fileName: String, url: String) {
        dao.insertDownload(DownloadItem(fileName = fileName, url = url))
    }

    suspend fun deleteDownload(id: Long) = dao.deleteDownloadById(id)

    suspend fun clearDownloads() = dao.clearDownloads()
}
