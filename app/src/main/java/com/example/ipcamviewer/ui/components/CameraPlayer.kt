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
    active: Boolean = true,
    playerGeneration: Int = 0,
    soundEnabled: Boolean = false
) {
    when (camera.playerEngine) {
        PlayerEngine.VLC -> VlcPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen,
            active = active,
            playerGeneration = playerGeneration,
            soundEnabled = soundEnabled
        )
        PlayerEngine.EXO -> ExoCameraPlayer(
            camera = camera,
            modifier = modifier,
            isFullScreen = isFullScreen
        )
    }
}
