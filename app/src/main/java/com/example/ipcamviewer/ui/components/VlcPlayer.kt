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
    var isLoading by remember(camera.id, isFullScreen) { mutableStateOf(true) }
    var errorMessage by remember(camera.id, isFullScreen) { mutableStateOf<String?>(null) }
    var hasVideo by remember(camera.id, isFullScreen) { mutableStateOf(false) }

    val playUrl = remember(camera.id, camera.rtspUrl, camera.username, isFullScreen) {
        camera.resolvePlayUrl(isFullScreen)
    }

    val holder = remember(camera.id, isFullScreen) { PlayerHolder() }

    // Hide spinner if Playing/Vout never arrives but stream is alive
    LaunchedEffect(camera.id, isFullScreen, playUrl) {
        delay(2500)
        if (!hasVideo) {
            isLoading = false
        }
    }

    DisposableEffect(camera.id, isFullScreen, playUrl) {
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
                isLoading = true
                errorMessage = null
                hasVideo = false
                val libVlc = LibVLC(
                    ctx.applicationContext,
                    arrayListOf(
                        "--network-caching=600",
                        "--rtsp-tcp"
                    )
                )
                val player = MediaPlayer(libVlc)
                val layout = VLCVideoLayout(ctx)
                try {
                    player.attachViews(layout, null, false, false)
                    val media = Media(libVlc, Uri.parse(playUrl))
                    media.setHWDecoderEnabled(true, false)
                    player.media = media
                    media.release()
                    player.setEventListener { event ->
                        when (event.type) {
                            MediaPlayer.Event.Buffering -> {
                                if (event.buffering >= 100f && hasVideo) {
                                    isLoading = false
                                }
                            }
                            MediaPlayer.Event.Playing,
                            MediaPlayer.Event.Vout,
                            MediaPlayer.Event.ESSelected -> {
                                hasVideo = true
                                isLoading = false
                                errorMessage = null
                                player.volume = if (isFullScreen) 100 else 0
                            }
                            MediaPlayer.Event.EncounteredError -> {
                                isLoading = false
                                errorMessage = "Ошибка потока"
                                Log.e(TAG, "Error: $playUrl")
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
            }
        )

        if (isLoading && errorMessage == null) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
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
        }
    }
}

private class PlayerHolder {
    var libVlc: LibVLC? = null
    var player: MediaPlayer? = null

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
        try {
            libVlc?.release()
        } catch (_: Exception) {
        }
        player = null
        libVlc = null
    }
}
