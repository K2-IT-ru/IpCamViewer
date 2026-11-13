package com.example.ipcamviewer.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.LayoutMode
import com.example.ipcamviewer.ui.components.CameraPlayer
import com.example.ipcamviewer.ui.theme.AppThemeMode
import com.example.ipcamviewer.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CameraGridScreen(
    viewModel: MainViewModel,
    onOpenDiscovery: () -> Unit,
    onOpenWireGuard: () -> Unit = {}
) {
    val cameras by viewModel.cameras.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val layoutMode by viewModel.layoutMode.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var cameraToDelete by remember { mutableStateOf<Camera?>(null) }
    var cameraToEdit by remember { mutableStateOf<Camera?>(null) }
    var themeMenu by remember { mutableStateOf(false) }

    var fullScreenCamera by remember { mutableStateOf<Camera?>(null) }
    var wasInFullScreen by remember { mutableStateOf(false) }
    // Bumping this destroys Lazy list items the same way switching grid layout does
    var gridRemount by remember { mutableIntStateOf(0) }

    val activity = LocalContext.current as? Activity
    DisposableEffect(fullScreenCamera) {
        if (fullScreenCamera == null) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose { }
    }

    LaunchedEffect(fullScreenCamera) {
        if (fullScreenCamera != null) {
            wasInFullScreen = true
        } else if (wasInFullScreen) {
            // Same effect as manually switching grid mode
            delay(300)
            gridRemount += 1
        }
    }

    if (fullScreenCamera != null) {
        val cam = fullScreenCamera!!
        BackHandler { fullScreenCamera = null }
        FullScreenCameraScreen(
            camera = cam,
            onBack = { fullScreenCamera = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "IP Cameras (${cameras.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 16.sp,
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.setLayoutMode(
                                if (layoutMode == LayoutMode.GRID) LayoutMode.COLUMN3
                                else LayoutMode.GRID
                            )
                        }
                    ) {
                        Icon(
                            if (layoutMode == LayoutMode.GRID) Icons.Default.ViewAgenda
                            else Icons.Default.GridView,
                            contentDescription = "Режим отображения"
                        )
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
                        text = "Нет камер\n+ → Techage / RTSP\n🔍 → ONVIF",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // key(gridRemount) fully drops Lazy list — same as switching layout mode
            key(gridRemount, layoutMode) {
                if (layoutMode == LayoutMode.COLUMN3) {
                    val screenH = LocalConfiguration.current.screenHeightDp.dp
                    val topPad = padding.calculateTopPadding()
                    val bottomPad = padding.calculateBottomPadding()
                    val rowH = ((screenH - topPad - bottomPad) / 3f).coerceAtLeast(120.dp)

                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = topPad,
                            bottom = bottomPad,
                            start = 2.dp,
                            end = 2.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = cameras,
                            key = { "${it.id}-r$gridRemount" }
                        ) { camera ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowH)
                                    .combinedClickable(
                                        onClick = { fullScreenCamera = camera },
                                        onLongClick = { cameraToEdit = camera }
                                    )
                            ) {
                                CameraPlayer(
                                    camera = camera,
                                    modifier = Modifier.fillMaxSize(),
                                    isFullScreen = false,
                                    active = true,
                                    playerGeneration = gridRemount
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
                        items(
                            items = cameras,
                            key = { "${it.id}-r$gridRemount" }
                        ) { camera ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .combinedClickable(
                                        onClick = { fullScreenCamera = camera },
                                        onLongClick = { cameraToEdit = camera }
                                    )
                            ) {
                                CameraPlayer(
                                    camera = camera,
                                    modifier = Modifier.fillMaxSize(),
                                    isFullScreen = false,
                                    active = true,
                                    playerGeneration = gridRemount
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
        }
    }

    if (showAddDialog) {
        AddCameraDialog(
            onDismiss = { showAddDialog = false },
            onConfirmRtsp = { name, url, user, pass ->
                viewModel.addCamera(name, url, user, pass)
                showAddDialog = false
            },
            onConfirmTechage = { name, host, user, pass ->
                viewModel.addTechageCamera(name, host, user, pass, channel = 1, stream = 0)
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
    onDismiss: () -> Unit,
    onConfirmRtsp: (name: String, url: String, user: String, pass: String) -> Unit,
    onConfirmTechage: (name: String, host: String, user: String, pass: String) -> Unit
) {
    var modeTechage by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("rtsp://") }
    var user by remember { mutableStateOf("admin") }
    var pass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить камеру") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeTechage,
                        onClick = { modeTechage = true },
                        label = { Text("Techage / XMeye") }
                    )
                    FilterChip(
                        selected = !modeTechage,
                        onClick = { modeTechage = false },
                        label = { Text("RTSP URL") }
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (modeTechage) {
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
                } else {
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (modeTechage) {
                        if (host.isNotBlank()) {
                            onConfirmTechage(
                                name.ifBlank { host.trim() },
                                host.trim(),
                                user.trim(),
                                pass
                            )
                        }
                    } else {
                        if (url.isNotBlank()) {
                            onConfirmRtsp(
                                name.ifBlank { "Camera" },
                                url.trim(),
                                user.trim(),
                                pass
                            )
                        }
                    }
                },
                enabled = if (modeTechage) host.isNotBlank() else url.isNotBlank()
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
