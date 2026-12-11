package com.tik_market.utils

import com.tik_market.api.ApiClient

object UrlUtils {

    /** Route Cloudinary video playback through our API so networks that reset
     * direct Cloudinary connections can still stream the video. */
    fun proxyCloudinaryVideo(url: String): String {
        if (!url.startsWith("https://res.cloudinary.com/") || !url.contains("/video/upload/")) return url
        val apiBase = ApiClient.getBaseUrls().firstOrNull()?.trimEnd('/') ?: return url
        return "$apiBase/reels/video.php?url=${ApiClient.encodeUri(url)}"
    }

    private fun decodeUrl(encoded: String): String {
        try {
            return encoded
                .replace("%3A", ":", ignoreCase = true)
                .replace("%2F", "/", ignoreCase = true)
                .replace("%3F", "?", ignoreCase = true)
                .replace("%3D", "=", ignoreCase = true)
                .replace("%26", "&", ignoreCase = true)
                .replace("%2B", "+", ignoreCase = true)
                .replace("%20", " ", ignoreCase = true)
                .replace("%2C", ",", ignoreCase = true)
                .replace("%2E", ".", ignoreCase = true)
                .replace("%5F", "_", ignoreCase = true)
                .replace("%2D", "-", ignoreCase = true)
        } catch (_: Exception) {
            return encoded
        }
    }

    /**
     * Resolves a URL to an absolute path using the currently working ApiClient base domain.
     * Bypasses ISP blocks (such as Orange Cameroun blocking onrender.com or workers.dev subdomains)
     * by routing media requests through whichever base URL is active and functional.
     */
    fun resolveSafeUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        if (url.startsWith("data:") || url.startsWith("#")) return url

        var cleanedUrl = url
        // If URL points to the PHP video proxy (video.php?url=...), unproxy it for web / non-PHP clients
        if (cleanedUrl.contains("video.php?url=")) {
            val encoded = cleanedUrl.substringAfter("video.php?url=").substringBefore("&")
            cleanedUrl = decodeUrl(encoded)
        }

        val activeBase = ApiClient.baseUrl.trimEnd('/')

        // 1. Resolve relative URLs against active base domain
        var absoluteUrl = if (!cleanedUrl.startsWith("http")) {
            val cleanPath = cleanedUrl.trimStart('/', '\\').replace("\\", "/")
            "$activeBase/$cleanPath"
        } else {
            cleanedUrl
        }

        // 2. Fix protocol for development tunnels
        if (absoluteUrl.startsWith("http://") && (absoluteUrl.contains("loca.lt") || absoluteUrl.contains("ngrok") || absoluteUrl.contains("cloudflare"))) {
            absoluteUrl = absoluteUrl.replace("http://", "https://")
        }

        // 3. Dynamic domain swap: if URL uses a backend host, swap it to activeBase
        if (absoluteUrl.contains("onrender.com") || absoluteUrl.contains("workers.dev") || absoluteUrl.contains("vercel.app")) {
            val uriWithoutScheme = absoluteUrl.removePrefix("https://").removePrefix("http://")
            val firstSlash = uriWithoutScheme.indexOf('/')
            val path = if (firstSlash >= 0) uriWithoutScheme.substring(firstSlash) else ""
            return "$activeBase$path"
        }

        return absoluteUrl
    }
}
