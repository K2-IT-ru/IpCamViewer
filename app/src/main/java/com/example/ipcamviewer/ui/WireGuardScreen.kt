package com.example.ipcamviewer.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FolderOpen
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ipcamviewer.data.WgState
import com.example.ipcamviewer.data.WireGuardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WireGuardScreen(
    wgManager: WireGuardManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val state by wgManager.state.collectAsStateWithLifecycle()
    val status by wgManager.statusMessage.collectAsStateWithLifecycle()
    val configText by wgManager.configText.collectAsStateWithLifecycle()
    var importError by remember { mutableStateOf<String?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch { wgManager.connect(configText) }
        }
    }

    val openConfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
                if (text.isNullOrBlank()) {
                    importError = "Файл пустой или не читается"
                } else {
                    wgManager.setConfigText(text.trim())
                    importError = null
                }
            } catch (e: Exception) {
                importError = "Не удалось открыть файл: ${e.message}"
            }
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

    val scroll = rememberScrollState()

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
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                text = "Как это работает",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Ключи НЕ генерируются в этом приложении.\n" +
                    "Обычно администратор VPN (роутер, VPS, Amnezia, wg-easy и т.п.) " +
                    "создаёт пир и выдаёт готовый файл .conf.\n" +
                    "В файле уже есть ваш PrivateKey, Address и настройки [Peer] " +
                    "(PublicKey сервера, Endpoint). Просто импортируйте .conf или вставьте текст.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        // text/* and application/octet-stream help pick .conf from Downloads
                        openConfLauncher.launch(
                            arrayOf(
                                "text/*",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    enabled = state != WgState.CONNECTING,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Файл .conf")
                }
                OutlinedButton(
                    onClick = {
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrBlank()) {
                            wgManager.setConfigText(clip.trim())
                            importError = null
                        } else {
                            importError = "Буфер обмена пуст"
                        }
                    },
                    enabled = state != WgState.CONNECTING,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Вставить")
                }
            }

            importError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = configText,
                onValueChange = {
                    wgManager.setConfigText(it)
                    importError = null
                },
                label = { Text("Конфиг WireGuard") },
                placeholder = {
                    Text(
                        """
                        [Interface]
                        PrivateKey = …
                        Address = 10.8.0.2/32
                        DNS = 1.1.1.1

                        [Peer]
                        PublicKey = …
                        Endpoint = vpn.example.com:51820
                        AllowedIPs = 0.0.0.0/0
                        """.trimIndent()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp),
                minLines = 14,
                maxLines = 30,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace
                ),
                enabled = state != WgState.CONNECTING
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { tryConnect() },
                    enabled = configText.isNotBlank() &&
                        state != WgState.CONNECTING &&
                        state != WgState.CONNECTED,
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
                text = "При первом подключении Android запросит разрешение VPN — это нормально.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Extra space so last buttons stay above keyboard / gesture bar
            Spacer(Modifier.padding(24.dp))
        }
    }
}
