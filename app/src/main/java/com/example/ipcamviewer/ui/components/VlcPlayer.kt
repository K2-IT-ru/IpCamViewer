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

/**
 * Simple VLC player (IpCamera-style).
 * [active]=false stops and releases RTSP so the same camera can open in fullscreen.
 */
@Composable
fun VlcPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    active: Boolean = true,
    playerGeneration: Int = 0
) {
    val context = LocalContext.current
    var isLoading by remember(camera.id, isFullScreen, playerGeneration, active) {
        mutableStateOf(active)
    }
    var errorMessage by remember(camera.id, isFullScreen, playerGeneration) {
        mutableStateOf<String?>(null)
    }

    val playUrl = remember(camera.id, camera.rtspUrl, camera.username, camera.isOnvif, isFullScreen) {
        camera.resolvePlayUrl(isFullScreen)
    }

    val holder = remember(camera.id, isFullScreen) { PlayerHolder() }

    // Start / stop when active or URL changes
    DisposableEffect(camera.id, isFullScreen, playUrl, active, playerGeneration) {
        if (!active) {
            holder.releasePlayerOnly()
            isLoading = false
            onDispose { }
        } else {
            isLoading = true
            errorMessage = null
            onDispose {
                holder.releasePlayerOnly()
            }
        }
    }

    LaunchedEffect(camera.id, isFullScreen, playUrl, active, playerGeneration) {
        if (!active) return@LaunchedEffect
        delay(3500)
        isLoading = false
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    holder.releasePlayerOnly()
                    val libVlc = LibVLC(
                        ctx.applicationContext,
                        arrayListOf("--network-caching=600", "--rtsp-tcp")
                    )
                    val player = MediaPlayer(libVlc)
                    val layout = VLCVideoLayout(ctx)
                    try {
                        player.attachViews(layout, null, false, false)
                        val media = Media(libVlc, Uri.parse(playUrl))
                        media.setHWDecoderEnabled(true, false)
                        player.media = media
                        media.release()
                        player.volume = if (isFullScreen) 100 else 0
                        player.setEventListener { event ->
                            when (event.type) {
                                MediaPlayer.Event.Playing -> {
                                    isLoading = false
                                    errorMessage = null
                                }
                                MediaPlayer.Event.EncounteredError -> {
                                    isLoading = false
                                    errorMessage = "Ошибка потока"
                                    Log.e(TAG, "Error url=$playUrl")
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
                        player.play()
                        Log.i(TAG, "Play fs=$isFullScreen url=$playUrl")
                    } catch (e: Exception) {
                        Log.e(TAG, "factory failed", e)
                        errorMessage = e.message
                        isLoading = false
                    }
                    holder.libVlc = libVlc
                    holder.player = player
                    layout
                },
                update = { /* keep */ }
            )
        }

        if (active && isLoading && errorMessage == null) {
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
    }
}

private class PlayerHolder {
    var player: MediaPlayer? = null
    var libVlc: LibVLC? = null

    fun releasePlayerOnly() {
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
        try {
            libVlc?.release()
        } catch (_: Exception) {
        }
        player = null
        libVlc = null
    }
}
