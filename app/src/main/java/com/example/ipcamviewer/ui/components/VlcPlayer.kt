package com.example.ipcamviewer.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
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
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val libVLC = remember {
        LibVLC(context, arrayListOf(
            "--rtsp-tcp",                    // force TCP for reliability
            "--network-caching=300",         // low latency
            "--live-caching=300",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--drop-late-frames",
            "--skip-frames",
            "--no-audio"                     // mute in grid; fullscreen enables below
        ))
    }

    val mediaPlayer = remember {
        MediaPlayer(libVLC)
    }

    DisposableEffect(camera.id) {
        val url = camera.getAuthenticatedRtspUrl()
        try {
            val media = Media(libVLC, Uri.parse(url))
            media.setHWDecoderEnabled(true, false)
            media.addOption(":network-caching=300")
            media.addOption(":rtsp-tcp")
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
                        if (isFullScreen) {
                            mediaPlayer.volume = 100
                        } else {
                            mediaPlayer.volume = 0
                        }
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        isLoading = false
                        errorMessage = "Ошибка VLC"
                    }
                    MediaPlayer.Event.EndReached -> {
                        // live stream shouldn't end; try restart
                        mediaPlayer.stop()
                        mediaPlayer.play()
                    }
                }
            }
            mediaPlayer.play()
        } catch (e: Exception) {
            errorMessage = e.message ?: "Ошибка"
            isLoading = false
        }

        onDispose {
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            libVLC.release()
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    mediaPlayer.attachViews(layout, null, false, false)
                }
            },
            update = { layout ->
                // re-attach if needed after config change
                try {
                    mediaPlayer.attachViews(layout, null, false, false)
                } catch (_: Exception) { }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoading && errorMessage == null) {
            CircularProgressIndicator(color = Color.White)
        }

        errorMessage?.let { msg ->
            Text(
                text = msg,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.6f))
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
