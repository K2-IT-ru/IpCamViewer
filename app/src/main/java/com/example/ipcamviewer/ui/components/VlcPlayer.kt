package com.example.ipcamviewer.ui.components

import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ipcamviewer.data.Camera
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private const val TAG = "VlcPlayer"

@Composable
fun VlcPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false
) {
    val context = LocalContext.current
    var isLoading by remember(camera.id, isFullScreen) { mutableStateOf(true) }
    var errorMessage by remember(camera.id, isFullScreen) { mutableStateOf<String?>(null) }
    var hasVideo by remember(camera.id, isFullScreen) { mutableStateOf(false) }
    var attempt by remember(camera.id, isFullScreen) { mutableIntStateOf(0) }

    val candidates = remember(camera.id, camera.rtspUrl, camera.username, isFullScreen) {
        camera.playUrlCandidates(isFullScreen)
    }

    val holder = remember(camera.id, isFullScreen) { PlayerHolder() }

    // Advance to next URL on timeout (main often fails, sub works)
    LaunchedEffect(camera.id, isFullScreen, attempt, hasVideo) {
        if (hasVideo) return@LaunchedEffect
        delay(if (isFullScreen) 3500L else 2500L)
        if (!hasVideo && attempt + 1 < candidates.size) {
            attempt += 1
        } else if (!hasVideo) {
            isLoading = false
        }
    }

    // (Re)start playback when attempt changes
    LaunchedEffect(camera.id, isFullScreen, attempt) {
        val player = holder.player ?: return@LaunchedEffect
        val lib = holder.libVlc ?: return@LaunchedEffect
        if (attempt !in candidates.indices) return@LaunchedEffect
        if (hasVideo && attempt == 0) return@LaunchedEffect

        val url = candidates[attempt]
        Log.i(TAG, "Try[$attempt] fs=$isFullScreen $url")
        isLoading = true
        errorMessage = null
        try {
            player.stop()
            val media = Media(lib, Uri.parse(url))
            media.setHWDecoderEnabled(true, false)
            media.addOption(":rtsp-tcp")
            media.addOption(if (isFullScreen) ":network-caching=800" else ":network-caching=300")
            player.media = media
            media.release()
            player.volume = if (isFullScreen) 100 else 0
            player.play()
        } catch (e: Exception) {
            Log.e(TAG, "play failed", e)
            if (attempt + 1 < candidates.size) {
                attempt += 1
            } else {
                isLoading = false
                errorMessage = "Нет видео"
            }
        }
    }

    DisposableEffect(camera.id, isFullScreen) {
        onDispose { holder.release() }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                holder.release()
                hasVideo = false
                isLoading = true
                errorMessage = null
                attempt = 0
                val libVlc = SharedLibVlc.get(ctx)
                val player = MediaPlayer(libVlc)
                val layout = VLCVideoLayout(ctx)
                try {
                    player.attachViews(layout, null, false, false)
                    player.setEventListener { event ->
                        when (event.type) {
                            MediaPlayer.Event.Playing,
                            MediaPlayer.Event.Vout -> {
                                hasVideo = true
                                isLoading = false
                                errorMessage = null
                            }
                            MediaPlayer.Event.EncounteredError -> {
                                Log.e(TAG, "Error attempt=$attempt")
                                if (attempt + 1 < candidates.size) {
                                    attempt += 1
                                } else {
                                    isLoading = false
                                    errorMessage = "Нет видео"
                                }
                            }
                            MediaPlayer.Event.EndReached -> {
                                try {
                                    player.stop()
                                    player.play()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                    // First play kicked by LaunchedEffect(attempt=0)
                    if (candidates.isNotEmpty()) {
                        val url = candidates[0]
                        val media = Media(libVlc, Uri.parse(url))
                        media.setHWDecoderEnabled(true, false)
                        media.addOption(":rtsp-tcp")
                        media.addOption(if (isFullScreen) ":network-caching=800" else ":network-caching=300")
                        player.media = media
                        media.release()
                        player.volume = if (isFullScreen) 100 else 0
                        player.play()
                        Log.i(TAG, "Play[0] fs=$isFullScreen $url")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "factory failed", e)
                    errorMessage = e.message
                    isLoading = false
                }
                holder.player = player
                holder.libVlc = libVlc
                layout
            }
        )

        if (isLoading && errorMessage == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(8.dp)
            )
        }

        errorMessage?.let { msg ->
            Text(
                text = msg,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(8.dp)
            )
        }

        if (!isFullScreen) {
            Text(
                text = camera.name,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        } else if (hasVideo && attempt > 0) {
            Text(
                text = "субпоток",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            )
        }
    }
}

private class PlayerHolder {
    var player: MediaPlayer? = null
    var libVlc: LibVLC? = null

    fun release() {
        try {
            player?.setEventListener(null)
        } catch (_: Exception) {
        }
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.detachViews()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        libVlc = null
    }
}
