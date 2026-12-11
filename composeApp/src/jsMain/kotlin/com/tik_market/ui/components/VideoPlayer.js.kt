package com.tik_market.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import org.w3c.dom.HTMLMediaElement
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
    onEnded: () -> Unit,
    audioOnly: Boolean,
    isMuted: Boolean,
    loop: Boolean
) {
    val videoId = remember { "media-player-js-${++videoIdCounter}" }
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentIsMuted by rememberUpdatedState(isMuted)
    val useAudioElement = audioOnly || isAudioMediaUrl(url)

    val safeUrl = remember(url) {
        com.tik_market.utils.UrlUtils.resolveSafeUrl(adaptCloudinaryQuality(url, quality))
    }

    DisposableEffect(safeUrl, useAudioElement) {
        val media = document.createElement(if (useAudioElement) "audio" else "video") as HTMLMediaElement
        media.id = videoId
        media.preload = "auto"
        media.muted = currentIsMuted
        media.autoplay = currentIsPlaying
        media.controls = false
        media.loop = loop

        // Do not set crossOrigin: ordinary playback does not require CORS, and many
        // public media hosts do not send Access-Control-Allow-Origin.
        val style = media.style
        style.setProperty("position", "fixed")
        style.setProperty("pointer-events", "none")
        if (useAudioElement) {
            style.setProperty("left", "-2px")
            style.setProperty("top", "-2px")
            style.setProperty("width", "1px")
            style.setProperty("height", "1px")
            style.setProperty("opacity", "0")
            media.setAttribute("aria-hidden", "true")
        } else {
            style.setProperty("top", "0")
            style.setProperty("left", "0")
            style.setProperty("width", "100vw")
            style.setProperty("height", "100dvh")
            style.setProperty("object-fit", "cover")
            style.setProperty("background-color", "black")
            style.setProperty("z-index", "5")
            (media as? HTMLVideoElement)?.apply {
                setAttribute("playsinline", "true")
                setAttribute("webkit-playsinline", "true")
            }
        }

        val onEndedHandler: (Event) -> Unit = { currentOnEnded() }
        media.addEventListener("ended", onEndedHandler)

        media.src = safeUrl
        document.body?.appendChild(media)

        media.load()
        if (currentIsPlaying) media.play().catch { }

        onDispose {
            try {
                media.removeEventListener("ended", onEndedHandler)
                media.pause()
                media.removeAttribute("src")
                media.load()
                media.parentNode?.removeChild(media)
            } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(videoId, safeUrl, isMuted) {
        val media = document.getElementById(videoId) as? HTMLMediaElement ?: return@LaunchedEffect
        media.muted = isMuted
    }

    LaunchedEffect(videoId, safeUrl, isPlaying, isMuted) {
        val media = document.getElementById(videoId) as? HTMLMediaElement ?: return@LaunchedEffect
        media.muted = currentIsMuted
        if (currentIsPlaying) {
            media.play().catch { }
        } else {
            media.pause()
        }
    }
}
