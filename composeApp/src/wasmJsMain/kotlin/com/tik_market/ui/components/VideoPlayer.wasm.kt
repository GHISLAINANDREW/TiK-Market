package com.tik_market.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

import com.tik_market.utils.ConnectionQuality

private fun adaptCloudinaryQuality(url: String, quality: ConnectionQuality): String {
    return url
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
    val videoId = remember { "story-video-${++videoIdCounter}" }

    val safeUrl = remember(url, quality) {
        val resolved = com.tik_market.utils.UrlUtils.resolveSafeUrl(url)
        adaptCloudinaryQuality(resolved, quality)
    }

    DisposableEffect(safeUrl) {
        val video = document.createElement("video") as HTMLVideoElement
        video.id = videoId
        video.src = safeUrl
        video.style.apply {
            position = "fixed"
            top = "0"
            left = "0"
            width = "100vw"
            height = "100vh"
            objectFit = "cover"
            backgroundColor = "black"
            zIndex = "1"
            setProperty("pointer-events", "none")
        }
        video.muted = false
        video.autoplay = true
        video.playsInline = true
        video.controls = false
        video.loop = false

        // Handle video end
        val onEndedHandler: (Event) -> Unit = { onEnded() }
        video.addEventListener("ended", onEndedHandler)

        val container = document.getElementById("composeApp") ?: document.body
        if (container != null && container.firstChild != null) {
            container.insertBefore(video, container.firstChild)
        } else {
            document.body?.appendChild(video)
        }

        try {
            video.play().catch {
                video.muted = true
                video.play()
            }
        } catch (_: Exception) {
            try { video.muted = true; video.play() } catch (_: Exception) { }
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

    // Update playback state
    LaunchedEffect(isPlaying) {
        val video = document.getElementById(videoId) as? HTMLVideoElement
        if (video != null) {
            if (isPlaying) {
                try { video.play() } catch (_: Exception) { }
            } else {
                video.pause()
            }
        }
    }
}
