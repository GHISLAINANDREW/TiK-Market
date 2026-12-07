package com.tik_market.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

import com.tik_market.utils.ConnectionQuality

private fun adaptCloudinaryQuality(url: String, quality: ConnectionQuality): String {
    if (!url.contains("res.cloudinary.com") || !url.contains("/video/upload/")) return url
    val level = when (quality) {
        ConnectionQuality.GOOD -> "q_auto:good"
        ConnectionQuality.MEDIUM -> "q_auto:good"
        ConnectionQuality.POOR -> "q_auto:low"
    }
    // Cloudinary transformations belong in the URL path, not the query string.
    val clean = url.replace(Regex("[?&]q_auto:(low|good|eco)"), "")
    return clean.replaceFirst("/video/upload/", "/video/upload/f_auto,$level/")
}

private var videoIdCounter = 0

@Composable
actual fun VideoPlayer(
    url: String,
    modifier: Modifier,
    isPlaying: Boolean,
    quality: ConnectionQuality,
    onEnded: () -> Unit
) {
    val videoId = remember { "story-video-js-${++videoIdCounter}" }

    // Do not change the source as connection estimates update: replacing src
    // interrupts HTMLMediaElement.play() and produces AbortError in the browser.
    val safeUrl = remember(url) {
        val resolved = com.tik_market.utils.UrlUtils.resolveSafeUrl(url)
        com.tik_market.utils.UrlUtils.proxyCloudinaryVideo(adaptCloudinaryQuality(resolved, quality))
    }

    DisposableEffect(safeUrl) {
        val video = document.createElement("video") as HTMLVideoElement
        video.id = videoId
        video.src = safeUrl
        val style = video.style
        style.setProperty("position", "fixed")
        style.setProperty("top", "0")
        style.setProperty("left", "0")
        style.setProperty("width", "100vw")
        style.setProperty("height", "100vh")
        style.setProperty("object-fit", "cover")
        style.setProperty("background-color", "black")
        style.setProperty("z-index", "5")
        style.setProperty("pointer-events", "none")
        
        // Start muted so browser autoplay policies allow the first frame to play.
        video.muted = true
        video.autoplay = true
        video.setAttribute("playsinline", "true")
        video.setAttribute("webkit-playsinline", "true")
        video.controls = false
        video.loop = false

        val onEndedHandler: (Event) -> Unit = { onEnded() }
        video.addEventListener("ended", onEndedHandler)

        document.body?.appendChild(video)

        video.load()
        video.play().catch { }

        onDispose {
            try {
                video.removeEventListener("ended", onEndedHandler)
                video.pause()
                video.removeAttribute("src")
                video.load()
                if (video.parentNode != null) {
                    video.parentNode?.removeChild(video)
                }
            } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(isPlaying) {
        val video = document.getElementById(videoId) as? HTMLVideoElement
        if (video != null) {
            if (isPlaying) {
                video.play().catch { }
            } else {
                video.pause()
            }
        }
    }
}
