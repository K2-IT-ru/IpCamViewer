package com.example.ipcamviewer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.PlayerEngine

@Composable
fun CameraPlayer(
    camera: Camera,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    /** Change this to force VLC view to remount (e.g. after leaving fullscreen). */
    playerGeneration: Int = 0
) {
    when (camera.playerEngine) {
        PlayerEngine.VLC -> VlcPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen,
            playerGeneration = playerGeneration
        )
        PlayerEngine.EXO -> ExoCameraPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen
        )
    }
}
