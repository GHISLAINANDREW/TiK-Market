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
    val videoId = remember { "story-video-js-${++videoIdCounter}" }

    val safeUrl = remember(url, quality) {
        val resolved = com.tik_market.utils.UrlUtils.resolveSafeUrl(url)
        adaptCloudinaryQuality(resolved, quality)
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
        style.setProperty("z-index", "-1")
        style.setProperty("pointer-events", "none")
        
        video.muted = false
        video.autoplay = true
        video.setAttribute("playsinline", "true")
        video.setAttribute("webkit-playsinline", "true")
        video.controls = false
        video.loop = false

        val onEndedHandler: (Event) -> Unit = { onEnded() }
        video.addEventListener("ended", onEndedHandler)

        val container = document.getElementById("composeApp") ?: document.body
        if (container != null && container.firstChild != null) {
            container.insertBefore(video, container.firstChild)
        } else {
            document.body?.appendChild(video)
        }

        js("""
        var p = video.play();
        if (p && p.then) {
            p.catch(function() {
                video.muted = true;
                video.play();
            });
        }
        """)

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
                js("video.play().catch(function(){});")
            } else {
                video.pause()
            }
        }
    }
}
