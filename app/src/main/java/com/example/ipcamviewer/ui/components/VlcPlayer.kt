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

    fun startAt(player: MediaPlayer, libVlc: org.videolan.libvlc.LibVLC, index: Int) {
        if (index !in candidates.indices) {
            isLoading = false
            if (!hasVideo) errorMessage = "Нет видео"
            return
        }
        val url = candidates[index]
        Log.i(TAG, "Try[$index/${candidates.size}] fs=$isFullScreen $url")
        isLoading = true
        errorMessage = null
        try {
            player.stop()
            val media = Media(libVlc, Uri.parse(url))
            media.setHWDecoderEnabled(true, false)
            media.addOption(":rtsp-tcp")
            media.addOption(if (isFullScreen) ":network-caching=800" else ":network-caching=300")
            if (!isFullScreen) {
                media.addOption(":clock-jitter=0")
                media.addOption(":clock-synchro=0")
            }
            player.media = media
            media.release()
            player.volume = if (isFullScreen) 100 else 0
            player.play()
        } catch (e: Exception) {
            Log.e(TAG, "startAt failed", e)
            attempt = index + 1
        }
    }

    // If still no video after a few seconds on this attempt — try next URL
    LaunchedEffect(camera.id, isFullScreen, attempt) {
        if (hasVideo) return@LaunchedEffect
        delay(if (isFullScreen) 3500 else 2500)
        if (!hasVideo && attempt + 1 < candidates.size) {
            Log.w(TAG, "Timeout attempt $attempt, next")
            attempt += 1
        } else if (!hasVideo) {
            isLoading = false
        }
    }

    DisposableEffect(camera.id, isFullScreen, attempt) {
        onDispose { /* player released when factory key changes / dispose below */ }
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
                            MediaPlayer.Event.Vout,
                            MediaPlayer.Event.ESSelected -> {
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
                    startAt(player, libVlc, 0)
                } catch (e: Exception) {
                    Log.e(TAG, "factory failed", e)
                    errorMessage = e.message
                    isLoading = false
                }
                holder.player = player
                holder.libVlc = libVlc
                layout
            },
            update = { _ ->
                val p = holder.player
                val lib = holder.libVlc
                if (p != null && lib != null && !hasVideo) {
                    startAt(p, lib, attempt)
                }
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
    var libVlc: org.videolan.libvlc.LibVLC? = null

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
