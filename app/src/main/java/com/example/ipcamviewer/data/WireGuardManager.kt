package com.example.ipcamviewer.data

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

enum class WgState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

/**
 * Встроенный WireGuard через официальную библиотеку tunnel.
 * Пользователь вставляет .conf — туннель поднимается без отдельного VPN-приложения.
 */
class WireGuardManager(private val context: Context) {

    private val TAG = "WireGuardManager"
    private val backend by lazy { GoBackend(context.applicationContext) }
    private var activeTunnel: Tunnel? = null
    private var lastConfigText: String = ""

    private val _state = MutableStateFlow(WgState.DISCONNECTED)
    val state: StateFlow<WgState> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _configText = MutableStateFlow("")
    val configText: StateFlow<String> = _configText.asStateFlow()

    fun setConfigText(text: String) {
        _configText.value = text
    }

    /** Intent для системного диалога «Разрешить VPN». null = уже разрешено. */
    fun prepareVpnIntent(): Intent? = VpnService.prepare(context)

    suspend fun connect(configText: String): Boolean = withContext(Dispatchers.IO) {
        try {
            _state.value = WgState.CONNECTING
            _statusMessage.value = "Подключение…"
            lastConfigText = configText

            val config = Config.parse(ByteArrayInputStream(configText.toByteArray(Charsets.UTF_8)))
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
                        else -> {}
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
        }
    }

    fun isConnected(): Boolean = _state.value == WgState.CONNECTED
}
