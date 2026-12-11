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
    val clean = url.replace(Regex("[?&]q_auto:(low|good|eco)"), "")
    return clean.replaceFirst("/video/upload/", "/video/upload/f_auto,$level/")
}

private var videoIdCounter = 0

@JsFun("""(video) => { 
    try { 
        video.play().catch(function(err){ 
            video.muted = true;
            video.play().catch(function(e){});
        }); 
    } catch(e){} 
}""")
private external fun playVideoJs(video: HTMLVideoElement)

@JsFun("""(video) => { try { video.pause(); } catch(e){} }""")
private external fun pauseVideoJs(video: HTMLVideoElement)

@Composable
actual fun VideoPlayer(
    url: String,
    modifier: Modifier,
    isPlaying: Boolean,
    quality: ConnectionQuality,
    onEnded: () -> Unit,
    audioOnly: Boolean
) {
    val videoId = remember { "story-video-${++videoIdCounter}" }

    val safeUrl = remember(url) {
        com.tik_market.utils.UrlUtils.resolveSafeUrl(url)
    }

    DisposableEffect(safeUrl) {
        val video = document.createElement("video") as HTMLVideoElement
        video.id = videoId
        video.src = safeUrl
        video.crossOrigin = "anonymous"
        video.preload = "auto"
        video.style.apply {
            position = "fixed"
            top = "0"
            left = "0"
            width = "100vw"
            height = "100vh"
            objectFit = "cover"
            backgroundColor = "black"
            zIndex = "5"
            setProperty("pointer-events", "none")
        }
        video.muted = !audioOnly
        video.autoplay = true
        video.playsInline = true
        video.controls = false
        video.loop = true

        val onEndedHandler: (Event) -> Unit = { onEnded() }
        video.addEventListener("ended", onEndedHandler)

        document.body?.appendChild(video)

        video.load()
        playVideoJs(video)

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

    LaunchedEffect(audioOnly) {
        val video = document.getElementById(videoId) as? HTMLVideoElement
        if (video != null) {
            video.muted = !audioOnly
        }
    }

    LaunchedEffect(isPlaying) {
        val video = document.getElementById(videoId) as? HTMLVideoElement
        if (video != null) {
            if (isPlaying) {
                playVideoJs(video)
            } else {
                pauseVideoJs(video)
            }
        }
    }
}
