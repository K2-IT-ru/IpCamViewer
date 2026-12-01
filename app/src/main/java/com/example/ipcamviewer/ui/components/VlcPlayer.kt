package com.example.ipcamviewer.ui.components

import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ipcamviewer.data.Camera
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private const val TAG = "VlcPlayer"

@Composable
fun VlcPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    active: Boolean = true,
    playerGeneration: Int = 0,
    soundEnabled: Boolean = false
) {
    var isLoading by remember(camera.id, isFullScreen, playerGeneration) { mutableStateOf(true) }
    var errorMessage by remember(camera.id, isFullScreen, playerGeneration) { mutableStateOf<String?>(null) }
    var urlIndex by remember(camera.id, isFullScreen, playerGeneration) { mutableIntStateOf(0) }

    val urls = remember(camera.id, camera.rtspUrl, camera.username, isFullScreen, playerGeneration) {
        camera.playUrls(isFullScreen)
    }

    val holder = remember { PlayerHolder() }

    // Apply mute/volume without recreating player
    LaunchedEffect(soundEnabled, isFullScreen) {
        val vol = when {
            !isFullScreen -> 0
            soundEnabled -> 100
            else -> 0
        }
        try {
            holder.player?.volume = vol
        } catch (_: Exception) {
        }
    }

    DisposableEffect(camera.id, isFullScreen, playerGeneration, active) {
        if (!active) {
            holder.release()
            isLoading = false
        }
        onDispose { holder.release() }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (active && urls.isNotEmpty()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    holder.release()
                    isLoading = true
                    errorMessage = null
                    urlIndex = 0

                    val libVlc = LibVLC(
                        ctx.applicationContext,
                        arrayListOf("--network-caching=600", "--rtsp-tcp")
                    )
                    val player = MediaPlayer(libVlc)
                    val layout = VLCVideoLayout(ctx)
                    val mainHandler = Handler(Looper.getMainLooper())

                    fun tryPlay(index: Int) {
                        if (index >= urls.size) {
                            isLoading = false
                            errorMessage = "Нет видео"
                            return
                        }
                        val url = urls[index]
                        Log.i(TAG, "try[$index] $url")
                        try {
                            player.stop()
                            val media = Media(libVlc, Uri.parse(url))
                            media.setHWDecoderEnabled(true, false)
                            player.media = media
                            media.release()
                            player.volume = if (isFullScreen && soundEnabled) 100 else 0
                            player.play()
                            mainHandler.postDelayed({
                                if (holder.player === player && holder.playing.not()) {
                                    Log.w(TAG, "timeout $index")
                                    tryPlay(index + 1)
                                }
                            }, 4000)
                        } catch (e: Exception) {
                            Log.e(TAG, "tryPlay", e)
                            tryPlay(index + 1)
                        }
                    }

                    try {
                        player.attachViews(layout, null, false, false)
                        player.setEventListener { event ->
                            when (event.type) {
                                MediaPlayer.Event.Playing -> {
                                    holder.playing = true
                                    isLoading = false
                                    errorMessage = null
                                    mainHandler.removeCallbacksAndMessages(null)
                                    player.volume = if (isFullScreen && soundEnabled) 100 else 0
                                }
                                MediaPlayer.Event.EncounteredError -> {
                                    holder.playing = false
                                    val next = urlIndex + 1
                                    urlIndex = next
                                    mainHandler.post { tryPlay(next) }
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
                        holder.libVlc = libVlc
                        holder.player = player
                        holder.handler = mainHandler
                        tryPlay(0)
                    } catch (e: Exception) {
                        Log.e(TAG, "factory", e)
                        errorMessage = e.message
                        isLoading = false
                    }
                    layout
                }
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
    var handler: Handler? = null
    @Volatile var playing: Boolean = false

    fun release() {
        playing = false
        try {
            handler?.removeCallbacksAndMessages(null)
        } catch (_: Exception) {
        }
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
        handler = null
    }
}
