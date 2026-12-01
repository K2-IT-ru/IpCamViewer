package com.example.ipcamviewer.data

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

private val Context.wgDataStore by preferencesDataStore("wireguard_prefs")

enum class WgState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

class WireGuardManager(private val context: Context) {

    private val TAG = "WireGuardManager"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backend by lazy { GoBackend(context.applicationContext) }
    private var activeTunnel: Tunnel? = null

    private val KEY_CONFIG = stringPreferencesKey("wg_config")
    private val KEY_AUTO_START = booleanPreferencesKey("wg_auto_start")

    private val _state = MutableStateFlow(WgState.DISCONNECTED)
    val state: StateFlow<WgState> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _configText = MutableStateFlow("")
    val configText: StateFlow<String> = _configText.asStateFlow()

    private val _autoStart = MutableStateFlow(false)
    val autoStart: StateFlow<Boolean> = _autoStart.asStateFlow()

    init {
        scope.launch {
            val prefs = context.wgDataStore.data.first()
            val saved = prefs[KEY_CONFIG] ?: ""
            if (saved.isNotBlank()) {
                _configText.value = saved
            }
            _autoStart.value = prefs[KEY_AUTO_START] ?: false
        }
    }

    fun setConfigText(text: String) {
        _configText.value = text
        scope.launch {
            context.wgDataStore.edit { prefs ->
                prefs[KEY_CONFIG] = text
            }
        }
    }

    fun setAutoStart(enabled: Boolean) {
        _autoStart.value = enabled
        scope.launch {
            context.wgDataStore.edit { prefs ->
                prefs[KEY_AUTO_START] = enabled
            }
        }
    }

    fun prepareVpnIntent(): Intent? = VpnService.prepare(context)

    /** Connect if auto-start is on and config is present (call from Activity start). */
    fun tryAutoConnect() {
        scope.launch {
            // wait until prefs loaded
            val prefs = context.wgDataStore.data.first()
            val enabled = prefs[KEY_AUTO_START] ?: false
            val cfg = prefs[KEY_CONFIG] ?: ""
            _autoStart.value = enabled
            if (cfg.isNotBlank()) _configText.value = cfg
            if (enabled && cfg.isNotBlank() && _state.value != WgState.CONNECTED) {
                // VPN permission may be required — only works if already granted
                if (VpnService.prepare(context) == null) {
                    connect(cfg)
                } else {
                    _statusMessage.value =
                        "Автозапуск: нужно один раз подключить VPN вручную (разрешение)"
                }
            }
        }
    }

    suspend fun connect(configText: String): Boolean = withContext(Dispatchers.IO) {
        try {
            _state.value = WgState.CONNECTING
            _statusMessage.value = "Подключение…"

            val text = configText.ifBlank { _configText.value }
            if (text.isBlank()) {
                _state.value = WgState.ERROR
                _statusMessage.value = "Конфиг пуст"
                return@withContext false
            }

            context.wgDataStore.edit { it[KEY_CONFIG] = text }
            _configText.value = text

            val config = Config.parse(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))
            val tunnel = object : Tunnel {
                override fun getName(): String = "IpCamViewer"
                override fun onStateChange(newState: Tunnel.State) {
                    Log.d(TAG, "Tunnel state: $newState")
                    when (newState) {
                        Tunnel.State.UP -> {
                            _state.value = WgState.CONNECTED
                            _statusMessage.value = "Подключено"
                        }
                        Tunnel.State.DOWN -> {
                            _state.value = WgState.DISCONNECTED
                            _statusMessage.value = "Отключено"
                        }
                        else -> { }
                    }
                }
            }
            activeTunnel = tunnel
            backend.setState(tunnel, Tunnel.State.UP, config)
            _state.value = WgState.CONNECTED
            _statusMessage.value = "Подключено"
            true
        } catch (e: Exception) {
            Log.e(TAG, "Connect failed", e)
            _state.value = WgState.ERROR
            _statusMessage.value = e.message ?: "Ошибка подключения"
            false
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        try {
            activeTunnel?.let { tunnel ->
                backend.setState(tunnel, Tunnel.State.DOWN, null)
            }
            activeTunnel = null
            _state.value = WgState.DISCONNECTED
            _statusMessage.value = "Отключено"
        } catch (e: Exception) {
            Log.e(TAG, "Disconnect failed", e)
            _statusMessage.value = e.message
            _state.value = WgState.DISCONNECTED
        }
    }

    fun disconnectBlocking() {
        try {
            activeTunnel?.let { tunnel ->
                backend.setState(tunnel, Tunnel.State.DOWN, null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "disconnectBlocking failed", e)
        } finally {
            activeTunnel = null
            _state.value = WgState.DISCONNECTED
            _statusMessage.value = "Отключено"
        }
    }

    fun isConnected(): Boolean = _state.value == WgState.CONNECTED
}
