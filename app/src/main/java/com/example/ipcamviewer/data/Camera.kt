package com.example.ipcamviewer.data

import java.util.UUID

enum class PlayerEngine {
    VLC, EXO
}

data class Camera(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rtspUrl: String,
    val username: String = "",
    val password: String = "",
    val isOnvif: Boolean = false,
    val onvifHost: String = "",
    /** ONVIF media profile token for PTZ */
    val profileToken: String = "",
    /** ONVIF device service URL (e.g. http://ip/onvif/device_service) */
    val onvifServiceUrl: String = "",
    val playerEngine: PlayerEngine = PlayerEngine.VLC
) {
    fun getAuthenticatedRtspUrl(): String {
        if (username.isBlank()) return rtspUrl
        // Already contains credentials?
        if (rtspUrl.contains("@")) return rtspUrl
        return try {
            val uri = android.net.Uri.parse(rtspUrl)
            val userInfo = if (password.isNotBlank()) "$username:$password" else username
            uri.buildUpon()
                .encodedAuthority("$userInfo@${uri.host}${if (uri.port != -1) ":${uri.port}" else ""}")
                .build()
                .toString()
        } catch (e: Exception) {
            rtspUrl
        }
    }

    fun hasPtz(): Boolean = isOnvif && (profileToken.isNotBlank() || onvifHost.isNotBlank())
}
