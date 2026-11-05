package com.tik_market.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

import com.tik_market.utils.ConnectionQuality

private fun adaptCloudinaryQuality(url: String, quality: ConnectionQuality): String {
    if (!url.contains("cloudinary.com")) return url
    val qualityParam = when (quality) {
        ConnectionQuality.GOOD    -> return url
        ConnectionQuality.MEDIUM -> "q_auto:good"
        ConnectionQuality.POOR   -> "q_auto:low"
    }
    val separator = if (url.contains("?")) "&" else "?"
    return "$url${separator}$qualityParam"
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

    DisposableEffect(url) {
        val video = document.createElement("video") as HTMLVideoElement
        video.id = videoId
        video.src = url
        video.style.apply {
            position = "fixed"
            top = "0"
            left = "0"
            width = "100%"
            height = "100%"
            objectFit = "contain"
            backgroundColor = "black"
            zIndex = "0"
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

        // Try playing the video. Les navigateurs bloquent l'autoplay avec du son si
        // l'utilisateur n'a pas interagi. On tente d'abord avec le son ; si la promesse
        // est rejetée, on relance en mode muet pour au moins démarrer la lecture.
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
