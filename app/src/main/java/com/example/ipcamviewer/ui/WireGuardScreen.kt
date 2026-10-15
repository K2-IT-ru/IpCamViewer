package com.example.ipcamviewer.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ipcamviewer.data.WgState
import com.example.ipcamviewer.data.WireGuardManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WireGuardScreen(
    wgManager: WireGuardManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by wgManager.state.collectAsStateWithLifecycle()
    val status by wgManager.statusMessage.collectAsStateWithLifecycle()
    val configText by wgManager.configText.collectAsStateWithLifecycle()

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch { wgManager.connect(configText) }
        }
    }

    fun tryConnect() {
        val prepare = wgManager.prepareVpnIntent()
        if (prepare != null) {
            vpnPermissionLauncher.launch(prepare)
        } else {
            scope.launch { wgManager.connect(configText) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("WireGuard VPN") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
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
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row {
                Icon(Icons.Default.VpnKey, contentDescription = null)
                Spacer(Modifier.padding(4.dp))
                Text(
                    text = when (state) {
                        WgState.CONNECTED -> "Статус: подключено"
                        WgState.CONNECTING -> "Статус: подключение…"
                        WgState.ERROR -> "Статус: ошибка"
                        WgState.DISCONNECTED -> "Статус: отключено"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = when (state) {
                        WgState.CONNECTED -> MaterialTheme.colorScheme.primary
                        WgState.ERROR -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            status?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }

            Text(
                text = "Вставьте конфиг WireGuard (.conf). После подключения камеры в локальной сети VPN будут доступны без отдельного приложения VPN.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = configText,
                onValueChange = { wgManager.setConfigText(it) },
                label = { Text("Конфиг WireGuard") },
                placeholder = {
                    Text(
                        """
                        [Interface]
                        PrivateKey = ...
                        Address = 10.0.0.2/32
                        DNS = 1.1.1.1

                        [Peer]
                        PublicKey = ...
                        Endpoint = vpn.example.com:51820
                        AllowedIPs = 0.0.0.0/0
                        """.trimIndent()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                minLines = 12,
                enabled = state != WgState.CONNECTING
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { tryConnect() },
                    enabled = configText.isNotBlank() && state != WgState.CONNECTING && state != WgState.CONNECTED,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (state == WgState.CONNECTING) "…" else "Подключить")
                }
                OutlinedButton(
                    onClick = { scope.launch { wgManager.disconnect() } },
                    enabled = state == WgState.CONNECTED || state == WgState.ERROR,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Отключить")
                }
            }

            Text(
                text = "При первом подключении Android запросит разрешение на VPN — это нормально. Туннель работает только пока открыто приложение (или пока система держит VpnService).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
