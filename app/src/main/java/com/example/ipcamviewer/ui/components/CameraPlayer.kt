package com.example.ipcamviewer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.PlayerEngine

/**
 * Unified player: VLC by default (better codec support), ExoPlayer as fallback.
 */
@Composable
fun CameraPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false
) {
    when (camera.playerEngine) {
        PlayerEngine.VLC -> VlcPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen
        )
        PlayerEngine.EXO -> ExoCameraPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen
        )
    }
}
