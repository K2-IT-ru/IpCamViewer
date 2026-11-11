package com.example.ipcamviewer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ipcamviewer.data.AppSettings
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.CameraRepository
import com.example.ipcamviewer.data.DiscoveredCamera
import com.example.ipcamviewer.data.OnvifHelper
import com.example.ipcamviewer.data.PlayerEngine
import com.example.ipcamviewer.data.ThemePreferences
import com.example.ipcamviewer.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CameraRepository(application)
    private val onvifHelper = OnvifHelper(application)
    private val themePrefs = ThemePreferences(application)
    private val appSettings = AppSettings(application)

    val cameras: StateFlow<List<Camera>> = repository.cameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<AppThemeMode> = themePrefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.DARK)

    val go2rtcBase: StateFlow<String> = appSettings.go2rtcBase
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveredCameras = MutableStateFlow<List<DiscoveredCamera>>(emptyList())
    val discoveredCameras: StateFlow<List<DiscoveredCamera>> = _discoveredCameras.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _selectedCameraId = MutableStateFlow<String?>(null)
    val selectedCameraId: StateFlow<String?> = _selectedCameraId.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { themePrefs.setThemeMode(mode) }
    }

    fun setGo2rtcBase(base: String) {
        viewModelScope.launch { appSettings.setGo2rtcBase(base) }
    }

    fun addCamera(name: String, rtspUrl: String, username: String = "", password: String = "") {
        viewModelScope.launch {
            repository.addCamera(
                Camera(
                    name = name,
                    rtspUrl = rtspUrl.trim(),
                    username = username,
                    password = password,
                    playerEngine = PlayerEngine.VLC
                )
            )
        }
    }

    fun addGo2rtcStream(name: String, streamName: String) {
        viewModelScope.launch {
            val base = go2rtcBase.value
            val url = AppSettings.streamUrl(base, streamName)
            if (url.isBlank()) {
                _errorMessage.value = "Сначала укажите адрес go2rtc в настройках (меню темы / go2rtc)"
                return@launch
            }
            repository.addCamera(
                Camera(
                    name = name.ifBlank { streamName },
                    rtspUrl = url,
                    username = "",
                    password = "",
                    playerEngine = PlayerEngine.VLC
                )
            )
        }
    }

    fun addTechageCamera(
        name: String,
        host: String,
        username: String,
        password: String,
        channel: Int = 1,
        stream: Int = 0
    ) {
        viewModelScope.launch {
            val url = Camera.techageRtspUnderscore(host, username, password, channel, stream)
            val h = host.trim().substringBefore(":")
            repository.addCamera(
                Camera(
                    name = name.ifBlank { h },
                    rtspUrl = url,
                    username = username,
                    password = password,
                    isOnvif = false,
                    onvifHost = h,
                    onvifServiceUrl = "http://$h:8899/onvif/device_service",
                    playerEngine = PlayerEngine.VLC
                )
            )
        }
    }

    fun updateCamera(camera: Camera) {
        viewModelScope.launch { repository.updateCamera(camera) }
    }

    fun removeCamera(id: String) {
        viewModelScope.launch { repository.removeCamera(id) }
    }

    fun selectCamera(id: String?) {
        _selectedCameraId.value = id
    }

    fun startDiscovery() {
        viewModelScope.launch {
            _isDiscovering.value = true
            _errorMessage.value = null
            _discoveredCameras.value = emptyList()
            try {
                val found = onvifHelper.discoverCameras()
                _discoveredCameras.value = found
                if (found.isEmpty()) {
                    _errorMessage.value =
                        "Автопоиск пуст. H.265 Techage: go2rtc→H.264 или ONVIF IP:8899."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Ошибка обнаружения: ${e.message}"
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    fun addManualOnvif(
        hostOrUrl: String,
        username: String,
        password: String,
        name: String?
    ) {
        viewModelScope.launch {
            _errorMessage.value = null
            val endpoint = onvifHelper.normalizeOnvifEndpoint(hostOrUrl)
            val host = android.net.Uri.parse(endpoint).host ?: hostOrUrl.substringBefore(":")
            val info = onvifHelper.getStreamInfo(endpoint, username, password)
            if (info != null) {
                repository.addCamera(
                    Camera(
                        name = name?.ifBlank { null } ?: host,
                        rtspUrl = info.rtspUri,
                        username = username,
                        password = password,
                        isOnvif = true,
                        onvifHost = host,
                        profileToken = info.profileToken,
                        onvifServiceUrl = info.serviceUrl,
                        playerEngine = PlayerEngine.VLC
                    )
                )
            } else {
                val url = Camera.techageRtspUnderscore(host, username, password)
                repository.addCamera(
                    Camera(
                        name = name?.ifBlank { null } ?: host,
                        rtspUrl = url,
                        username = username,
                        password = password,
                        isOnvif = true,
                        onvifHost = host,
                        onvifServiceUrl = endpoint,
                        playerEngine = PlayerEngine.VLC
                    )
                )
                _errorMessage.value =
                    "ONVIF URI нет. Добавлен прямой RTSP. Для H.265 лучше go2rtc."
            }
        }
    }

    fun addDiscoveredCamera(
        discovered: DiscoveredCamera,
        username: String,
        password: String,
        name: String? = null
    ) {
        viewModelScope.launch {
            _errorMessage.value = null
            val endpoint = discovered.serviceUrl.ifBlank {
                "http://${discovered.host}:8899/onvif/device_service"
            }
            val info = onvifHelper.getStreamInfo(endpoint, username, password)
            if (info != null) {
                repository.addCamera(
                    Camera(
                        name = name ?: discovered.name.ifBlank { discovered.host },
                        rtspUrl = info.rtspUri,
                        username = username,
                        password = password,
                        isOnvif = true,
                        onvifHost = discovered.host,
                        profileToken = info.profileToken,
                        onvifServiceUrl = info.serviceUrl,
                        playerEngine = PlayerEngine.VLC
                    )
                )
            } else {
                val url = Camera.techageRtspUnderscore(discovered.host, username, password)
                repository.addCamera(
                    Camera(
                        name = name ?: discovered.name.ifBlank { discovered.host },
                        rtspUrl = url,
                        username = username,
                        password = password,
                        isOnvif = true,
                        onvifHost = discovered.host,
                        onvifServiceUrl = endpoint,
                        playerEngine = PlayerEngine.VLC
                    )
                )
                _errorMessage.value =
                    "ONVIF URI нет. Прямой RTSP. При одном кадре H.265 — go2rtc."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
