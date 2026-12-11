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

@JsFun("""(video, allowMutedRetry) => {
    try {
        if (!video) return;
        const p = video.play();
        if (p && typeof p.catch === "function") {
            p.catch(function() {
                if (!allowMutedRetry) return;
                video.muted = true;
                const retry = video.play();
                if (retry && typeof retry.catch === "function") {
                    retry.catch(function() {});
                }
            });
        }
    } catch (e) {}
}""")
private external fun playVideoJs(video: HTMLMediaElement?, allowMutedRetry: Boolean)

@JsFun("""(video) => {
    try {
        if (!video) return;
        video.pause();
    } catch (e) {}
}""")
private external fun pauseVideoJs(video: HTMLMediaElement?)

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
private external fun getVideoErrorJs(video: HTMLMediaElement?): String

@JsFun("""(msg) => {
    try { console.error(msg); } catch (e) {}
}""")
private external fun logErrorJs(msg: String)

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
    val videoId = remember { "media-player-${++videoIdCounter}" }
    val useAudioElement = audioOnly || isAudioMediaUrl(url)
    // Keep the selected rendition stable while the connection monitor updates.
    val safeUrl = remember(url) {
        com.tik_market.utils.UrlUtils.resolveSafeUrl(adaptCloudinaryQuality(url, quality))
    }

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentIsMuted by rememberUpdatedState(isMuted)
    val currentOnEnded by rememberUpdatedState(onEnded)

    var isReady by remember(safeUrl) { mutableStateOf(false) }

    DisposableEffect(videoId, safeUrl, useAudioElement) {
        isReady = false

        val media = (document.createElement(if (useAudioElement) "audio" else "video") as HTMLMediaElement).apply {
            id = videoId
            preload = "auto"
            muted = currentIsMuted
            autoplay = currentIsPlaying
            controls = false
            this.loop = loop

            style.apply {
                position = "fixed"
                setProperty("pointer-events", "none")
                if (useAudioElement) {
                    setProperty("left", "-2px")
                    setProperty("top", "-2px")
                    setProperty("width", "1px")
                    setProperty("height", "1px")
                    setProperty("opacity", "0")
                } else {
                    position = "fixed"
                    top = "0"
                    left = "0"
                    width = "100vw"
                    height = "100dvh"
                    objectFit = "cover"
                    backgroundColor = "black"
                    zIndex = "5"
                }
            }

            src = safeUrl
        }
        if (useAudioElement) {
            media.setAttribute("aria-hidden", "true")
        } else {
            (media as? HTMLVideoElement)?.apply {
                playsInline = true
                setAttribute("webkit-playsinline", "true")
            }
        }

        val onCanPlay: (Event) -> Unit = {
            isReady = true
            if (currentIsPlaying) {
                media.muted = currentIsMuted
                playVideoJs(media, !useAudioElement)
            }
        }

        val onLoadedData: (Event) -> Unit = {
            isReady = true
        }

        val onEndedHandler: (Event) -> Unit = {
            currentOnEnded()
        }

        val onErrorHandler: (Event) -> Unit = {
            val errDetail = getVideoErrorJs(media)
            logErrorJs("[MediaPlayer.wasm] id=$videoId | ${if (useAudioElement) "audio" else "video"} | error=$errDetail")
        }

        media.addEventListener("canplay", onCanPlay)
        media.addEventListener("loadeddata", onLoadedData)
        media.addEventListener("ended", onEndedHandler)
        media.addEventListener("error", onErrorHandler)

        document.body?.appendChild(media)
        media.load()

        onDispose {
            try {
                media.removeEventListener("canplay", onCanPlay)
                media.removeEventListener("loadeddata", onLoadedData)
                media.removeEventListener("ended", onEndedHandler)
                media.removeEventListener("error", onErrorHandler)
                pauseVideoJs(media)
                media.removeAttribute("src")
                media.parentNode?.removeChild(media)
            } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(videoId, safeUrl, isMuted) {
        val media = document.getElementById(videoId) as? HTMLMediaElement ?: return@LaunchedEffect
        media.muted = isMuted
    }

    LaunchedEffect(videoId, safeUrl, isPlaying, isReady, isMuted) {
        val media = document.getElementById(videoId) as? HTMLMediaElement ?: return@LaunchedEffect
        media.muted = currentIsMuted
        if (currentIsPlaying) {
            if (isReady || media.readyState >= 2) playVideoJs(media, !useAudioElement)
        } else {
            pauseVideoJs(media)
        }
    }
}
