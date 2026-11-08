package com.example.ipcamviewer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ipcamviewer.data.DiscoveredCamera
import com.example.ipcamviewer.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isDiscovering by viewModel.isDiscovering.collectAsStateWithLifecycle()
    val discovered by viewModel.discoveredCameras.collectAsStateWithLifecycle()
    val error by viewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedDevice by remember { mutableStateOf<DiscoveredCamera?>(null) }
    var showManual by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (discovered.isEmpty() && !isDiscovering) {
            viewModel.startDiscovery()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ONVIF") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { showManual = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Вручную")
                    }
                    IconButton(
                        onClick = { viewModel.startDiscovery() },
                        enabled = !isDiscovering
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Techage / XMeye / iCSee: ONVIF часто порт 8899. Можно ввести IP вручную (+).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (isDiscovering) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Поиск камер в сети…")
                }
            }

            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            if (!isDiscovering && discovered.isEmpty() && error == null) {
                Text(
                    text = "Камеры не найдены автоматически.\nДобавьте вручную (+) или пресет Techage на главном экране.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(discovered) { device ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDevice = device }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = device.name.ifBlank { device.host },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = device.host,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (device.serviceUrl.isNotBlank()) {
                                Text(
                                    text = device.serviceUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showManual = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Добавить ONVIF вручную (IP:8899)")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.startDiscovery() },
                enabled = !isDiscovering,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isDiscovering) "Идёт поиск…" else "Искать снова")
            }
        }
    }

    selectedDevice?.let { device ->
        CredentialsDialog(
            title = "Добавить ${device.host}",
            defaultName = device.name.ifBlank { device.host },
            onDismiss = { selectedDevice = null },
            onConfirm = { user, pass, name ->
                viewModel.addDiscoveredCamera(device, user, pass, name)
                selectedDevice = null
                onBack()
            }
        )
    }

    if (showManual) {
        ManualOnvifDialog(
            onDismiss = { showManual = false },
            onConfirm = { host, user, pass, name ->
                viewModel.addManualOnvif(host, user, pass, name)
                showManual = false
                onBack()
            }
        )
    }
}

@Composable
private fun ManualOnvifDialog(
    onDismiss: () -> Unit,
    onConfirm: (host: String, user: String, pass: String, name: String) -> Unit
) {
    var host by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ONVIF вручную") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "IP или URL. Для Techage часто: 192.168.1.x:8899",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("IP или host:порт") },
                    placeholder = { Text("192.168.1.64:8899") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Логин") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (host.isNotBlank()) {
                        onConfirm(host.trim(), username.trim(), password, name.trim())
                    }
                },
                enabled = host.isNotBlank()
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun CredentialsDialog(
    title: String,
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (user: String, pass: String, name: String) -> Unit
) {
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(defaultName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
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
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Логин") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(username.trim(), password, name.trim())
            }) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
