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

@JsFun("""(video) => { 
    try { 
        if (!video) return;
        const p = video.play(); 
        if (p && typeof p.catch === "function") {
            p.catch(function(err){ 
                video.muted = true;
                const retry = video.play();
                if (retry && typeof retry.catch === "function") {
                    retry.catch(function(e){});
                }
            }); 
        }
    } catch(e){} 
}""")
private external fun playVideoJs(video: HTMLVideoElement?)

@JsFun("""(video) => { 
    try { 
        if (!video) return;
        video.pause(); 
    } catch(e){} 
}""")
private external fun pauseVideoJs(video: HTMLVideoElement?)

@JsFun("""(video) => {
    if (!video || !video.error) return "unknown";
    switch (video.error.code) {
        case 1: return "MEDIA_ERR_ABORTED (1)";
        case 2: return "MEDIA_ERR_NETWORK (2)";
        case 3: return "MEDIA_ERR_DECODE (3)";
        case 4: return "MEDIA_ERR_SRC_NOT_SUPPORTED (4)";
        default: return "CODE_" + video.error.code;
    }
}""")
private external fun getVideoErrorJs(video: HTMLVideoElement?): String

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
    val videoId = remember { "story-video-${++videoIdCounter}" }
    val adaptedUrl = remember(url, quality) { adaptCloudinaryQuality(url, quality) }
    val safeUrl = remember(adaptedUrl) {
        com.tik_market.utils.UrlUtils.resolveSafeUrl(adaptedUrl)
    }

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentAudioOnly by rememberUpdatedState(audioOnly)
    val currentIsMuted by rememberUpdatedState(isMuted)
    val currentOnEnded by rememberUpdatedState(onEnded)

    var isReady by remember(safeUrl) { mutableStateOf(false) }

    DisposableEffect(videoId, safeUrl) {
        isReady = false

        val video = (document.createElement("video") as HTMLVideoElement).apply {
            id = videoId
            crossOrigin = "anonymous"
            preload = "auto"
            muted = if (currentAudioOnly) false else currentIsMuted
            autoplay = currentIsPlaying
            playsInline = true
            controls = false
            if (loop) {
                setAttribute("loop", "true")
            }

            style.apply {
                position = "fixed"
                top = "0"
                left = "0"
                width = "100vw"
                height = "100dvh"
                objectFit = "cover"
                backgroundColor = "black"
                zIndex = "5"
                setProperty("pointer-events", "none")
            }

            src = safeUrl
        }

        val onCanPlay: (Event) -> Unit = {
            isReady = true
            if (currentIsPlaying) {
                video.muted = if (currentAudioOnly) false else currentIsMuted
                playVideoJs(video)
            }
        }

        val onLoadedData: (Event) -> Unit = {
            isReady = true
        }

        val onEndedHandler: (Event) -> Unit = {
            currentOnEnded()
        }

        val onErrorHandler: (Event) -> Unit = {
            val errDetail = getVideoErrorJs(video)
            println("[VideoPlayer.wasm] id=$videoId | error=$errDetail | url=$safeUrl")
        }

        video.addEventListener("canplay", onCanPlay)
        video.addEventListener("loadeddata", onLoadedData)
        video.addEventListener("ended", onEndedHandler)
        video.addEventListener("error", onErrorHandler)

        document.body?.appendChild(video)
        video.load()

        onDispose {
            try {
                video.removeEventListener("canplay", onCanPlay)
                video.removeEventListener("loadeddata", onLoadedData)
                video.removeEventListener("ended", onEndedHandler)
                video.removeEventListener("error", onErrorHandler)
                pauseVideoJs(video)
                video.removeAttribute("src")
                video.parentNode?.removeChild(video)
            } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(videoId, safeUrl, isMuted, audioOnly) {
        val video = document.getElementById(videoId) as? HTMLVideoElement ?: return@LaunchedEffect
        video.muted = if (audioOnly) false else isMuted
    }

    LaunchedEffect(videoId, safeUrl, isPlaying, isReady) {
        val video = document.getElementById(videoId) as? HTMLVideoElement ?: return@LaunchedEffect
        video.muted = if (currentAudioOnly) false else currentIsMuted
        if (isPlaying) {
            if (isReady || video.readyState >= 2) {
                playVideoJs(video)
            }
        } else {
            pauseVideoJs(video)
        }
    }
}
