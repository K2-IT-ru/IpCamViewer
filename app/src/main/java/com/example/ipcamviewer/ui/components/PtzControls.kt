package com.example.ipcamviewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ipcamviewer.data.PtzController
import kotlinx.coroutines.launch

/**
 * On-screen PTZ pad: press & hold to move, release to stop.
 */
@Composable
fun PtzControls(
    ptz: PtzController,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    fun move(pan: Float, tilt: Float, zoom: Float = 0f) {
        scope.launch { ptz.continuousMove(pan, tilt, zoom) }
    }

    fun stop() {
        scope.launch { ptz.stop() }
    }

    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HoldButton(Icons.Default.KeyboardArrowUp, "Вверх", onPress = { move(0f, 0.6f) }, onRelease = { stop() })

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldButton(Icons.Default.KeyboardArrowLeft, "Влево", onPress = { move(-0.6f, 0f) }, onRelease = { stop() })
            HoldButton(Icons.Default.Stop, "Стоп", tint = Color(0xFFE53935), onPress = { stop() }, onRelease = {})
            HoldButton(Icons.Default.KeyboardArrowRight, "Вправо", onPress = { move(0.6f, 0f) }, onRelease = { stop() })
        }

        HoldButton(Icons.Default.KeyboardArrowDown, "Вниз", onPress = { move(0f, -0.6f) }, onRelease = { stop() })

        Spacer(Modifier.size(4.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HoldButton(Icons.Default.Add, "Zoom +", onPress = { move(0f, 0f, 0.5f) }, onRelease = { stop() })
            HoldButton(Icons.Default.Remove, "Zoom −", onPress = { move(0f, 0f, -0.5f) }, onRelease = { stop() })
        }
    }
}

@Composable
private fun HoldButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    onPress: () -> Unit,
    onRelease: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        try {
                            tryAwaitRelease()
                        } finally {
                            onRelease()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(28.dp))
    }
}
