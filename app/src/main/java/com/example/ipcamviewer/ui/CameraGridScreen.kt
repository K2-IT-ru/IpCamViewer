package com.example.ipcamviewer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.ui.components.CameraPlayer
import com.example.ipcamviewer.ui.theme.AppThemeMode
import com.example.ipcamviewer.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CameraGridScreen(
    viewModel: MainViewModel,
    onCameraClick: (Camera) -> Unit,
    onOpenDiscovery: () -> Unit,
    onOpenWireGuard: () -> Unit = {}
) {
    val cameras by viewModel.cameras.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val go2rtcBase by viewModel.go2rtcBase.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var showGo2rtcSettings by remember { mutableStateOf(false) }
    var cameraToDelete by remember { mutableStateOf<Camera?>(null) }
    var cameraToEdit by remember { mutableStateOf<Camera?>(null) }
    var themeMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("IP Cameras (${cameras.size})") },
                actions = {
                    IconButton(onClick = { showGo2rtcSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "go2rtc")
                    }
                    Box {
                        IconButton(onClick = { themeMenu = true }) {
                            Icon(Icons.Default.Palette, contentDescription = "Тема")
                        }
                        DropdownMenu(
                            expanded = themeMenu,
                            onDismissRequest = { themeMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (themeMode == AppThemeMode.DARK) "● Тёмная" else "Тёмная")
                                },
                                onClick = {
                                    viewModel.setThemeMode(AppThemeMode.DARK)
                                    themeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (themeMode == AppThemeMode.TERMINAL) "● Terminal"
                                        else "Terminal (зелёный)"
                                    )
                                },
                                onClick = {
                                    viewModel.setThemeMode(AppThemeMode.TERMINAL)
                                    themeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (themeMode == AppThemeMode.SYSTEM) "● Системная"
                                        else "Системная"
                                    )
                                },
                                onClick = {
                                    viewModel.setThemeMode(AppThemeMode.SYSTEM)
                                    themeMenu = false
                                }
                            )
                        }
                    }
                    IconButton(onClick = onOpenWireGuard) {
                        Icon(Icons.Default.VpnKey, contentDescription = "WireGuard VPN")
                    }
                    IconButton(onClick = onOpenDiscovery) {
                        Icon(Icons.Default.Search, contentDescription = "ONVIF Discovery")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add camera")
            }
        }
    ) { padding ->
        if (cameras.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.VideocamOff,
                        contentDescription = null,
                        modifier = Modifier.padding(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Нет камер\n+ → Techage / RTSP / go2rtc\n⚙ → адрес go2rtc (H.265→H.264)",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val columns = when {
                cameras.size == 1 -> 1
                cameras.size <= 4 -> 2
                cameras.size <= 9 -> 3
                else -> 4
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(cameras, key = { it.id }) { camera ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .combinedClickable(
                                onClick = { onCameraClick(camera) },
                                onLongClick = { cameraToEdit = camera }
                            )
                    ) {
                        CameraPlayer(
                            camera = camera,
                            modifier = Modifier.fillMaxSize(),
                            isFullScreen = false
                        )
                        IconButton(
                            onClick = { cameraToDelete = camera },
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Удалить",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGo2rtcSettings) {
        var base by remember(go2rtcBase) { mutableStateOf(go2rtcBase) }
        AlertDialog(
            onDismissRequest = { showGo2rtcSettings = false },
            title = { Text("Сервер go2rtc") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Перекод H.265→H.264 делается на ПК/NAS (go2rtc), не в телефоне.\nУкажите адрес, например:\nhttp://192.168.88.10:1984\nили\nrtsp://192.168.88.10:8554",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = base,
                        onValueChange = { base = it },
                        label = { Text("Адрес go2rtc") },
                        placeholder = { Text("http://192.168.88.10:1984") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setGo2rtcBase(base)
                    showGo2rtcSettings = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showGo2rtcSettings = false }) { Text("Отмена") }
            }
        )
    }

    if (showAddDialog) {
        AddCameraDialog(
            go2rtcConfigured = go2rtcBase.isNotBlank(),
            onDismiss = { showAddDialog = false },
            onConfirmRtsp = { name, url, user, pass ->
                viewModel.addCamera(name, url, user, pass)
                showAddDialog = false
            },
            onConfirmTechage = { name, host, user, pass, stream ->
                viewModel.addTechageCamera(name, host, user, pass, channel = 1, stream = stream)
                showAddDialog = false
            },
            onConfirmGo2rtc = { name, streamName ->
                viewModel.addGo2rtcStream(name, streamName)
                showAddDialog = false
            }
        )
    }

    cameraToEdit?.let { cam ->
        EditCameraDialog(
            camera = cam,
            onDismiss = { cameraToEdit = null },
            onSave = { updated ->
                viewModel.updateCamera(updated)
                cameraToEdit = null
            }
        )
    }

    cameraToDelete?.let { cam ->
        AlertDialog(
            onDismissRequest = { cameraToDelete = null },
            title = { Text("Удалить камеру?") },
            text = { Text("Удалить «${cam.name}»?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeCamera(cam.id)
                    cameraToDelete = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { cameraToDelete = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun EditCameraDialog(
    camera: Camera,
    onDismiss: () -> Unit,
    onSave: (Camera) -> Unit
) {
    var name by remember { mutableStateOf(camera.name) }
    var url by remember { mutableStateOf(camera.rtspUrl) }
    var user by remember { mutableStateOf(camera.username) }
    var pass by remember { mutableStateOf(camera.password) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменить камеру") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Для H.265 вставьте URL с go2rtc, например rtsp://IP:8554/cam1",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("RTSP URL") },
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Логин") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Пароль") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        camera.copy(
                            name = name.trim().ifBlank { camera.name },
                            rtspUrl = url.trim(),
                            username = user.trim(),
                            password = pass
                        )
                    )
                },
                enabled = url.isNotBlank()
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun AddCameraDialog(
    go2rtcConfigured: Boolean,
    onDismiss: () -> Unit,
    onConfirmRtsp: (name: String, url: String, user: String, pass: String) -> Unit,
    onConfirmTechage: (name: String, host: String, user: String, pass: String, stream: Int) -> Unit,
    onConfirmGo2rtc: (name: String, streamName: String) -> Unit
) {
    var mode by remember { mutableStateOf(if (go2rtcConfigured) 2 else 0) } // 0 techage, 1 rtsp, 2 go2rtc
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("rtsp://") }
    var user by remember { mutableStateOf("admin") }
    var pass by remember { mutableStateOf("") }
    var stream by remember { mutableIntStateOf(1) }
    var streamName by remember { mutableStateOf("cam1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить камеру") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        label = { Text("Techage") }
                    )
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text("RTSP") }
                    )
                    FilterChip(
                        selected = mode == 2,
                        onClick = { mode = 2 },
                        label = { Text("go2rtc") }
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when (mode) {
                    0 -> {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("IP камеры") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            label = { Text("Логин") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Пароль") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = stream == 0,
                                onClick = { stream = 0 },
                                label = { Text("Основной") }
                            )
                            FilterChip(
                                selected = stream == 1,
                                onClick = { stream = 1 },
                                label = { Text("Субпоток") }
                            )
                        }
                        Text(
                            text = "Прямой H.265 с камеры. Если один кадр — используйте go2rtc.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    1 -> {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("RTSP URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            label = { Text("Логин (если не в URL)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Пароль") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    else -> {
                        if (!go2rtcConfigured) {
                            Text(
                                text = "Сначала ⚙ укажите адрес сервера go2rtc.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedTextField(
                            value = streamName,
                            onValueChange = { streamName = it },
                            label = { Text("Имя потока в go2rtc") },
                            placeholder = { Text("cam1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Должно совпадать с ключом в go2rtc.yaml (streams: cam1: ...)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (mode) {
                        0 -> if (host.isNotBlank()) {
                            onConfirmTechage(
                                name.ifBlank { host.trim() },
                                host.trim(),
                                user.trim(),
                                pass,
                                stream
                            )
                        }
                        1 -> if (url.isNotBlank()) {
                            onConfirmRtsp(
                                name.ifBlank { "Camera" },
                                url.trim(),
                                user.trim(),
                                pass
                            )
                        }
                        else -> if (streamName.isNotBlank() && go2rtcConfigured) {
                            onConfirmGo2rtc(
                                name.ifBlank { streamName.trim() },
                                streamName.trim()
                            )
                        }
                    }
                },
                enabled = when (mode) {
                    0 -> host.isNotBlank()
                    1 -> url.isNotBlank()
                    else -> streamName.isNotBlank() && go2rtcConfigured
                }
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
