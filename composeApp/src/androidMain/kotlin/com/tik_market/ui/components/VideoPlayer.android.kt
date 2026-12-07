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
    if (!url.contains("res.cloudinary.com") || !url.contains("/video/upload/")) return url
    val level = when (quality) {
        ConnectionQuality.GOOD -> "q_auto:good"
        ConnectionQuality.MEDIUM -> "q_auto:good"
        ConnectionQuality.POOR -> "q_auto:low"
    }
    // Cloudinary transformations are path components, not query parameters.
    val clean = url.replace(Regex("[?&]q_auto:(low|good|eco)"), "")
    return clean.replaceFirst("/video/upload/", "/video/upload/f_auto,$level/")
}

@Composable
actual fun VideoPlayer(
    url: String,
    modifier: Modifier,
    isPlaying: Boolean,
    quality: ConnectionQuality,
    onEnded: () -> Unit,
    audioOnly: Boolean
) {
    // Keep the active media source stable while connection quality is re-estimated.
    val safeUrl = remember(url) {
        UrlUtils.proxyCloudinaryVideo(adaptCloudinaryQuality(UrlUtils.resolveSafeUrl(url), quality))
    }
    
    // Keyed ONLY on safeUrl to stay on the video stream without reloading mid-play
    val playUri = remember(safeUrl) { 
        PersistentMediaCache.getCachedPath(safeUrl) ?: safeUrl 
    }
    
    // Background caching for NEXT time
    LaunchedEffect(safeUrl) {
        if (PersistentMediaCache.getCachedPath(safeUrl) == null) {
            PersistentMediaCache.cacheMediaAsync(safeUrl)
        }
    }

    val isAudio = audioOnly || remember(url) {
        url.substringBefore('?').substringBefore('#').let { mediaUrl ->
            mediaUrl.endsWith(".mp3", true) ||
                mediaUrl.endsWith(".wav", true) ||
                mediaUrl.endsWith(".m4a", true) ||
                mediaUrl.endsWith(".aac", true) ||
                mediaUrl.endsWith(".ogg", true) ||
                mediaUrl.endsWith(".opus", true) ||
                mediaUrl.contains("/audio/", true) ||
                mediaUrl.contains("/voice", true) ||
                mediaUrl.contains("/voices/", true)
        }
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
