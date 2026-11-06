package com.tik_market.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.tik_market.cache.PersistentMediaCache
import com.tik_market.utils.ConnectionQuality
import com.tik_market.utils.UrlUtils

/**
 * Appends Cloudinary quality params to the URL if it targets Cloudinary.
 * e.g. ?q_auto:low (poor), ?q_auto:good (good), no param (default).
 */
private fun adaptCloudinaryQuality(url: String, quality: ConnectionQuality): String {
    if (!url.contains("cloudinary.com")) return url
    val qualityParam = when (quality) {
        ConnectionQuality.GOOD    -> return url          // full quality
        ConnectionQuality.MEDIUM -> "q_auto:good"
        ConnectionQuality.POOR   -> "q_auto:low"
    }
    val separator = if (url.contains("?")) "&" else "?"
    return "$url${separator}$qualityParam"
}

@Composable
actual fun VideoPlayer(
    url: String,
    modifier: Modifier,
    isPlaying: Boolean,
    quality: ConnectionQuality,
    onEnded: () -> Unit
) {
    val safeUrl = remember(url) { UrlUtils.resolveSafeUrl(url) }
    
    // Keyed ONLY on safeUrl to stay on the video stream without reloading mid-play
    val playUri = remember(safeUrl) { 
        PersistentMediaCache.getCachedPath(safeUrl) ?: safeUrl 
    }
    
    // Background caching for NEXT time
    SideEffect {
        if (PersistentMediaCache.getCachedPath(safeUrl) == null) {
            PersistentMediaCache.cacheMediaAsync(safeUrl)
        }
    }

    val isAudio = remember(playUri) {
        playUri.endsWith(".mp3", true) || 
        playUri.endsWith(".wav", true) || 
        playUri.endsWith(".m4a", true) || 
        playUri.endsWith(".aac", true) || 
        playUri.contains("audio", true) ||
        playUri.contains("voice", true) ||
        playUri.contains("voices", true)
    }

    if (isAudio) {
        DisposableEffect(playUri, isPlaying) {
            var player: android.media.MediaPlayer? = try {
                android.media.MediaPlayer().apply {
                    setDataSource(playUri)
                    setOnPreparedListener { if (isPlaying) start() }
                    setOnCompletionListener { onEnded() }
                    setOnErrorListener { _, _, _ -> onEnded(); true }
                    prepareAsync()
                }
            } catch (_: Exception) {
                onEnded()
                null
            }

            onDispose {
                try {
                    player?.stop()
                    player?.release()
                } catch (_: Exception) {}
            }
        }
    } else {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse(playUri))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        if (isPlaying) start()
                    }
                    setOnCompletionListener { onEnded() }
                    setOnErrorListener { _, _, _ ->
                        onEnded()
                        true
                    }
                }
            },
            modifier = modifier,
            update = { vv ->
                if (isPlaying) {
                    if (!vv.isPlaying) vv.start()
                } else {
                    if (vv.isPlaying) vv.pause()
                }
            }
        )
    }
}
