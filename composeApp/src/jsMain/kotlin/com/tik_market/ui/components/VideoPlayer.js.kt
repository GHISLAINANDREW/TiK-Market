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
    val clean = url.replace(Regex("[?&]q_auto:(low|good|eco)"), "").replace("f_auto,", "")
    return clean.replaceFirst("/video/upload/", "/video/upload/f_mp4,$level/")
}

private var videoIdCounter = 0

@Composable
actual fun VideoPlayer(
    url: String,
    modifier: Modifier,
    isPlaying: Boolean,
    quality: ConnectionQuality,
    onEnded: () -> Unit,
    audioOnly: Boolean,
    isMuted: Boolean,
    loop: Boolean
) {
    val videoId = remember { "story-video-js-${++videoIdCounter}" }

    val adaptedUrl = remember(url, quality) { adaptCloudinaryQuality(url, quality) }
    val safeUrl = remember(adaptedUrl) {
        com.tik_market.utils.UrlUtils.resolveSafeUrl(adaptedUrl)
    }

    DisposableEffect(safeUrl) {
        val video = document.createElement("video") as HTMLVideoElement
        video.id = videoId
        video.src = safeUrl
        video.crossOrigin = "anonymous"
        video.preload = "auto"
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

        video.muted = if (audioOnly) false else isMuted
        video.autoplay = true
        video.setAttribute("playsinline", "true")
        video.setAttribute("webkit-playsinline", "true")
        video.controls = false
        if (loop) {
            video.setAttribute("loop", "true")
        }

        val onEndedHandler: (Event) -> Unit = { onEnded() }
        video.addEventListener("ended", onEndedHandler)
        video.addEventListener("error", { e -> println("[VideoPlayer.js] Error: $e") })

        document.body?.appendChild(video)

        video.load()
        video.play().catch {
            video.muted = true
            video.play().catch { }
        }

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

    LaunchedEffect(isMuted, audioOnly) {
        val video = document.getElementById(videoId) as? HTMLVideoElement
        if (video != null) {
            video.muted = if (audioOnly) false else isMuted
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
