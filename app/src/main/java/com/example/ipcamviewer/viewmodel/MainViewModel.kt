package com.example.ipcamviewer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ipcamviewer.data.Camera
import com.example.ipcamviewer.data.CameraRepository
import com.example.ipcamviewer.data.DiscoveredCamera
import com.example.ipcamviewer.data.OnvifHelper
import com.example.ipcamviewer.data.PlayerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CameraRepository(application)
    private val onvifHelper = OnvifHelper(application)

    val cameras: StateFlow<List<Camera>> = repository.cameras
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _discoveredCameras = MutableStateFlow<List<DiscoveredCamera>>(emptyList())
    val discoveredCameras: StateFlow<List<DiscoveredCamera>> = _discoveredCameras.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _selectedCameraId = MutableStateFlow<String?>(null)
    val selectedCameraId: StateFlow<String?> = _selectedCameraId.asStateFlow()

    fun addCamera(name: String, rtspUrl: String, username: String = "", password: String = "") {
        viewModelScope.launch {
            repository.addCamera(
                Camera(
                    name = name,
                    rtspUrl = rtspUrl.trim(),
                    username = username,
                    password = password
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
                    _errorMessage.value = "Камеры не найдены. Проверьте, что устройство и камеры в одной сети Wi-Fi."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Ошибка обнаружения: ${e.message}"
            } finally {
                _isDiscovering.value = false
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
            val endpoint = discovered.serviceUrl.ifBlank { discovered.host }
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
                val url = if (username.isNotBlank()) {
                    "rtsp://$username:$password@${discovered.host}:554/stream1"
                } else {
                    "rtsp://${discovered.host}:554/stream1"
                }
                repository.addCamera(
                    Camera(
                        name = name ?: discovered.name.ifBlank { discovered.host },
                        rtspUrl = url,
                        username = username,
                        password = password,
                        isOnvif = true,
                        onvifHost = discovered.host,
                        onvifServiceUrl = "http://${discovered.host}/onvif/device_service",
                        playerEngine = PlayerEngine.VLC
                    )
                )
                _errorMessage.value =
                    "RTSP URI не получен через ONVIF. Добавлен шаблонный URL — отредактируйте при необходимости."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
