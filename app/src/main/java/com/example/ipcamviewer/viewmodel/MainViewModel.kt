package com.example.ipcamviewer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.CameraRepository
import com.example.ipcamviewer.data.DiscoveredCamera
import com.example.ipcamviewer.data.LayoutMode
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

    val cameras: StateFlow<List<Camera>> = repository.cameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<AppThemeMode> = themePrefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.DARK)

    val layoutMode: StateFlow<LayoutMode> = themePrefs.layoutMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LayoutMode.GRID)

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveredCameras = MutableStateFlow<List<DiscoveredCamera>>(emptyList())
    val discoveredCameras: StateFlow<List<DiscoveredCamera>> = _discoveredCameras.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { themePrefs.setThemeMode(mode) }
    }

    fun setLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { themePrefs.setLayoutMode(mode) }
    }

    fun addCamera(name: String, rtspUrl: String, username: String = "", password: String = "") {
        viewModelScope.launch {
            val host = try {
                android.net.Uri.parse(rtspUrl.trim()).host.orEmpty()
            } catch (_: Exception) {
                ""
            }
            repository.addCamera(
                Camera(
                    name = name,
                    rtspUrl = rtspUrl.trim(),
                    username = username,
                    password = password,
                    onvifHost = host,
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
            // Always store stable Techage URL (sub for preview preference stored as main ref)
            val h = host.trim().substringBefore(":")
            val url = Camera.techageRtspUnderscore(h, username, password, channel, 0)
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
                        "Камеры не найдены. Добавьте Techage/RTSP вручную или ONVIF IP:8899."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Ошибка обнаружения: ${e.message}"
            } finally {
                _isDiscovering.value = false
            }
        }
    }

    /** Store STABLE Techage RTSP, keep ONVIF endpoint only for PTZ. */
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
            val profile = info?.profileToken.orEmpty()
            // Prefer stable path-style URL for playback (GetStreamUri often one-shot)
            val playUrl = Camera.techageRtspUnderscore(host, username, password, stream = 0)
            repository.addCamera(
                Camera(
                    name = name?.ifBlank { null } ?: host,
                    rtspUrl = playUrl,
                    username = username,
                    password = password,
                    isOnvif = true,
                    onvifHost = host,
                    profileToken = profile,
                    onvifServiceUrl = info?.serviceUrl ?: endpoint,
                    playerEngine = PlayerEngine.VLC
                )
            )
            if (info == null) {
                _errorMessage.value = "ONVIF профиль не получен. Добавлен Techage RTSP."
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
            val playUrl = Camera.techageRtspUnderscore(
                discovered.host, username, password, stream = 0
            )
            repository.addCamera(
                Camera(
                    name = name ?: discovered.name.ifBlank { discovered.host },
                    rtspUrl = playUrl,
                    username = username,
                    password = password,
                    isOnvif = true,
                    onvifHost = discovered.host,
                    profileToken = info?.profileToken.orEmpty(),
                    onvifServiceUrl = info?.serviceUrl ?: endpoint,
                    playerEngine = PlayerEngine.VLC
                )
            )
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
