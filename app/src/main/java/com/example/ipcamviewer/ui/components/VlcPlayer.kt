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
    var isLoading by remember(camera.id) { mutableStateOf(true) }
    var errorMessage by remember(camera.id) { mutableStateOf<String?>(null) }
    var attempt by remember(camera.id) { mutableIntStateOf(0) }

    val candidates = remember(camera.id, camera.rtspUrl, camera.username, camera.password) {
        camera.playCandidates()
    }

    // H.265 needs hardware MediaCodec; software often shows a single frame
    val libVLC = remember {
        LibVLC(
            context.applicationContext,
            arrayListOf(
                "--rtsp-tcp",
                "--network-caching=2000",
                "--live-caching=2000",
                "--file-caching=2000",
                "--clock-jitter=0",
                "--clock-synchro=0",
                "--drop-late-frames",
                "--skip-frames",
                "--no-audio",
                "--no-video-title-show",
                "--codec=mediacodec_ndk,mediacodec_jni,all",
                "--avcodec-hw=any"
            )
        )
    }

    val mediaPlayer = remember { MediaPlayer(libVLC) }
    var layoutReady by remember { mutableStateOf(false) }

    fun startPlayback(index: Int) {
        if (index !in candidates.indices) {
            isLoading = false
            errorMessage =
                "Нет видео.\nДля Techage H.265 лучше go2rtc→H.264.\n" +
                    "Настройки: укажите сервер go2rtc и добавьте поток.\n" +
                    candidates.firstOrNull().orEmpty()
            return
        }
        val playUrl = candidates[index]
        Log.i(TAG, "Try[$index]: $playUrl")
        isLoading = true
        errorMessage = null
        try {
            mediaPlayer.stop()
            val media = Media(libVLC, Uri.parse(playUrl))
            // force HW path for HEVC when available
            media.setHWDecoderEnabled(true, true)
            media.addOption(":network-caching=2000")
            media.addOption(":rtsp-tcp")
            media.addOption(":rtsp-frame-buffer-size=2000000")
            media.addOption(":no-audio")
            media.addOption(":codec=mediacodec_ndk,mediacodec_jni,all")
            if (!playUrl.contains("user=") && camera.username.isNotBlank()) {
                media.addOption(":rtsp-user=${camera.username}")
                media.addOption(":rtsp-pwd=${camera.password}")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
        } catch (e: Exception) {
            Log.e(TAG, "startPlayback failed", e)
            attempt = index + 1
        }
    }

    DisposableEffect(camera.id, layoutReady, attempt) {
        if (layoutReady) {
            mediaPlayer.setEventListener { event ->
                when (event.type) {
                    MediaPlayer.Event.Buffering -> {
                        if (event.buffering < 100f) isLoading = true
                    }
                    MediaPlayer.Event.Playing -> {
                        isLoading = false
                        errorMessage = null
                        mediaPlayer.volume = if (isFullScreen) 100 else 0
                        Log.i(TAG, "Playing: ${candidates.getOrNull(attempt)}")
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        Log.w(TAG, "Error on attempt $attempt")
                        val next = attempt + 1
                        if (next < candidates.size) {
                            attempt = next
                        } else {
                            isLoading = false
                            errorMessage =
                                "Нет видео (в т.ч. H.265).\n" +
                                    "Поставьте go2rtc и добавьте поток H.264.\n" +
                                    "${candidates.getOrNull(attempt)}"
                        }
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
            startPlayback(attempt)
        }

        onDispose {
            try {
                mediaPlayer.setEventListener(null)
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
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(8.dp)
            )
        }

        if (!isFullScreen) {
            Text(
                text = camera.name + if (attempt > 0) " · try ${attempt + 1}" else "",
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
