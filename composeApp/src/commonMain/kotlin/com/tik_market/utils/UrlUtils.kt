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

    /**
     * Resolves a URL to an absolute path using the currently working ApiClient base domain.
     * Bypasses ISP blocks (such as Orange Cameroun blocking onrender.com or workers.dev subdomains)
     * by routing media requests through whichever base URL is active and functional.
     */
    fun resolveSafeUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        if (url.startsWith("data:") || url.startsWith("#")) return url

        val activeBase = ApiClient.baseUrl.trimEnd('/')

        // 1. Resolve relative URLs against active base domain
        var absoluteUrl = if (!url.startsWith("http")) {
            val cleanPath = url.trimStart('/', '\\').replace("\\", "/")
            "$activeBase/$cleanPath"
        } else {
            url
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

