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
    audioOnly: Boolean,
    isMuted: Boolean,
    loop: Boolean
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

    val isAudio = audioOnly || isAudioMediaUrl(url)
    val currentIsPlaying = rememberUpdatedState(isPlaying)
    val currentIsMuted = rememberUpdatedState(isMuted)
    val currentOnEnded = rememberUpdatedState(onEnded)

    if (isAudio) {
        var player by remember(playUri) { mutableStateOf<android.media.MediaPlayer?>(null) }
        var isPrepared by remember(playUri) { mutableStateOf(false) }

        DisposableEffect(playUri, loop) {
            val mediaPlayer = android.media.MediaPlayer()
            try {
                mediaPlayer.setDataSource(playUri)
                mediaPlayer.isLooping = loop
                mediaPlayer.setOnPreparedListener { preparedPlayer ->
                    isPrepared = true
                    preparedPlayer.setVolume(if (currentIsMuted.value) 0f else 1f, if (currentIsMuted.value) 0f else 1f)
                    if (currentIsPlaying.value) preparedPlayer.start()
                }
                mediaPlayer.setOnCompletionListener { currentOnEnded.value() }
                mediaPlayer.setOnErrorListener { _, _, _ -> currentOnEnded.value(); true }
                player = mediaPlayer
                mediaPlayer.prepareAsync()
            } catch (_: Exception) {
                player = null
                currentOnEnded.value()
            }

            onDispose {
                isPrepared = false
                player = null
                try {
                    mediaPlayer.stop()
                    mediaPlayer.release()
                } catch (_: Exception) {}
            }
        }

        LaunchedEffect(player, isPrepared, isPlaying, isMuted) {
            val activePlayer = player ?: return@LaunchedEffect
            if (!isPrepared) return@LaunchedEffect
            activePlayer.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
            if (isPlaying) {
                if (!activePlayer.isPlaying) activePlayer.start()
            } else if (activePlayer.isPlaying) {
                activePlayer.pause()
            }
        }
    } else {
        var videoPlayer by remember(playUri) { mutableStateOf<android.media.MediaPlayer?>(null) }
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.parse(playUri))
                    setOnPreparedListener { mp ->
                        videoPlayer = mp
                        mp.isLooping = loop
                        mp.setVolume(if (currentIsMuted.value) 0f else 1f, if (currentIsMuted.value) 0f else 1f)
                        if (currentIsPlaying.value) start()
                    }
                    setOnCompletionListener { currentOnEnded.value() }
                    setOnErrorListener { _, _, _ ->
                        currentOnEnded.value()
                        true
                    }
                }
            },
            modifier = modifier,
            update = { vv ->
                videoPlayer?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                if (isPlaying) {
                    if (!vv.isPlaying) vv.start()
                } else {
                    if (vv.isPlaying) vv.pause()
                }
            }
        )
        DisposableEffect(playUri) {
            onDispose { videoPlayer = null }
        }
    }
}
