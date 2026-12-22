package com.example.util

import android.net.Uri
import com.example.model.SearchEngine
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlUtils {
    private val DOMAIN_REGEX =
        Regex("^(https?://)?([\\w-]+\\.)+[\\w-]{2,}(:\\d+)?(/\\S*)?$", RegexOption.IGNORE_CASE)

    fun isLikelyUrl(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return false
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return true
        }
        return DOMAIN_REGEX.matches(trimmed)
    }

    fun isViewSourceUrl(input: String): Boolean =
        input.trim().startsWith("view-source:", ignoreCase = true)

    fun stripViewSourcePrefix(input: String): String =
        input.trim().removePrefix("view-source:").removePrefix("VIEW-SOURCE:").trim()

    fun resolveInputToUrl(input: String, engine: SearchEngine): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        return if (isLikelyUrl(trimmed)) {
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        } else {
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
            engine.searchUrlTemplate + encoded
        }
    }

    fun normalizeShortcutUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank() || !host.contains('.')) {
            return null
        }
        return withScheme
    }

    fun extractDisplayHost(url: String): String {
        if (url.isBlank()) return ""
        return try {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    fun isSecureUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true)

    fun isSafeWebScheme(url: String): Boolean {
        val scheme = try {
            Uri.parse(url).scheme?.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        }
        return scheme == "http" || scheme == "https"
    }
}
