package com.tik_market.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tik_market.utils.ConnectionQuality

/**
 * Cross-platform video player for story / reel videos.
 *
 * @param quality If the URL points to a Cloudinary-hosted video, this quality
 *   level is used to request an adaptive bitrate variant (q_auto).
 */
@Composable
expect fun VideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    quality: ConnectionQuality = ConnectionQuality.GOOD,
    onEnded: () -> Unit = {},
    audioOnly: Boolean = false,
    isMuted: Boolean = true,
    loop: Boolean = true
)

/** Detect audio URLs whose path does not explicitly tell the caller what kind of player to use. */
internal fun isAudioMediaUrl(url: String): Boolean {
    val path = url.substringBefore('#').substringBefore('?').lowercase()
    val extension = path.substringAfterLast('.', "")
    return extension in setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "aiff") ||
        path.contains("/audio/") || path.contains("/voice/") || path.contains("/voices/") ||
        path.contains("/music/")
}
