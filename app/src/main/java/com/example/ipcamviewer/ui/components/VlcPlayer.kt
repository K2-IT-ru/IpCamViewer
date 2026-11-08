package com.example.ipcamviewer.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun VlcPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false
) {
    val context = LocalContext.current
    var isLoading by remember(camera.id) { mutableStateOf(true) }
    var errorMessage by remember(camera.id) { mutableStateOf<String?>(null) }

    val libVLC = remember {
        LibVLC(
            context.applicationContext,
            arrayListOf(
                "--rtsp-tcp",
                "--network-caching=1000",
                "--live-caching=1000",
                "--file-caching=1000",
                "--clock-jitter=0",
                "--clock-synchro=0",
                "--drop-late-frames",
                "--skip-frames",
                "--no-audio",
                "--no-video-title-show",
                "--avcodec-hw=any"
            )
        )
    }

    val mediaPlayer = remember { MediaPlayer(libVLC) }
    var layoutReady by remember { mutableStateOf(false) }

    DisposableEffect(camera.id, layoutReady) {
        if (layoutReady) {
            isLoading = true
            errorMessage = null
            try {
                // Xiongmai/Techage: full URL with path credentials; others: plain + options
                val playUrl = if (camera.hasPathCredentials()) {
                    camera.rtspUrl.trim()
                } else {
                    camera.getPlainRtspUrl()
                }
                val media = Media(libVLC, Uri.parse(playUrl))
                media.setHWDecoderEnabled(true, false)
                media.addOption(":network-caching=1000")
                media.addOption(":rtsp-tcp")
                media.addOption(":rtsp-frame-buffer-size=500000")
                if (!camera.hasPathCredentials() && camera.username.isNotBlank()) {
                    media.addOption(":rtsp-user=${camera.username}")
                    media.addOption(":rtsp-pwd=${camera.password}")
                }
                mediaPlayer.media = media
                media.release()

                mediaPlayer.setEventListener { event ->
                    when (event.type) {
                        MediaPlayer.Event.Buffering -> {
                            isLoading = event.buffering < 100f
                        }
                        MediaPlayer.Event.Playing -> {
                            isLoading = false
                            errorMessage = null
                            mediaPlayer.volume = if (isFullScreen) 100 else 0
                        }
                        MediaPlayer.Event.EncounteredError -> {
                            isLoading = false
                            errorMessage =
                                "Нет видео. Для Techage/XMeye: URL вида\n" +
                                    "rtsp://IP:554/user=admin&password=XXX&channel=1&stream=0.sdp?real_stream"
                        }
                        MediaPlayer.Event.EndReached -> {
                            try {
                                mediaPlayer.stop()
                                mediaPlayer.play()
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
                mediaPlayer.play()
            } catch (e: Exception) {
                errorMessage = e.message ?: "Ошибка VLC"
                isLoading = false
            }
        }

        onDispose {
            try {
                mediaPlayer.stop()
                mediaPlayer.detachViews()
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayer.stop()
                mediaPlayer.detachViews()
                mediaPlayer.release()
                libVLC.release()
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    try {
                        mediaPlayer.attachViews(layout, null, false, false)
                        layoutReady = true
                    } catch (_: Exception) {
                    }
                }
            },
            update = { layout ->
                try {
                    mediaPlayer.attachViews(layout, null, false, false)
                    if (!layoutReady) layoutReady = true
                } catch (_: Exception) {
                }
            },
            modifier = Modifier.fillMaxSize()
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
                    .background(Color.Black.copy(alpha = 0.7f))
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
