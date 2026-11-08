package com.example.ipcamviewer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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

    val cameras: StateFlow<List<Camera>> = repository.cameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<AppThemeMode> = themePrefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.DARK)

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

    /** Techage / XMeye / iCSee path-style RTSP. */
    fun addTechageCamera(
        name: String,
        host: String,
        username: String,
        password: String,
        channel: Int = 1,
        stream: Int = 0
    ) {
        viewModelScope.launch {
            val url = Camera.techageRtsp(host, username, password, channel, stream)
            repository.addCamera(
                Camera(
                    name = name.ifBlank { host },
                    rtspUrl = url,
                    username = username,
                    password = password,
                    isOnvif = false,
                    onvifHost = host.trim().substringBefore(":"),
                    onvifServiceUrl = "http://${host.trim().substringBefore(":")}:8899/onvif/device_service",
                    playerEngine = PlayerEngine.VLC
                )
            )
        }
    }

    fun removeCamera(id: String) {
        viewModelScope.launch {
            repository.removeCamera(id)
        }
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
                        "Камеры не найдены multicast-поиском. Для Techage укажите адрес вручную (часто ONVIF :8899) или добавьте RTSP-пресет Techage."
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
            val host = android.net.Uri.parse(endpoint).host ?: hostOrUrl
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
                // Fall back to Techage-style RTSP (common for XM when ONVIF stream fails)
                val url = Camera.techageRtsp(host, username, password)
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
                    "ONVIF не отдал URI. Добавлен Techage RTSP ($url). При необходимости смените stream=0/1."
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
                val url = Camera.techageRtsp(discovered.host, username, password)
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
                    "ONVIF URI недоступен. Добавлен Techage RTSP. Проверьте пароль и что RTSP включён в камере."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
