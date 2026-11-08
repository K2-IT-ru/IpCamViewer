package com.example.ipcamviewer.data

import java.net.URLEncoder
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
    val profileToken: String = "",
    val onvifServiceUrl: String = "",
    val playerEngine: PlayerEngine = PlayerEngine.VLC
) {
    /** RTSP URL with credentials embedded (URL-encoded). */
    fun getAuthenticatedRtspUrl(): String {
        val base = rtspUrl.trim()
        if (username.isBlank()) return base
        if (base.contains("@")) return base
        return try {
            val uri = android.net.Uri.parse(base)
            val user = URLEncoder.encode(username, Charsets.UTF_8.name())
                .replace("+", "%20")
            val pass = if (password.isNotBlank()) {
                URLEncoder.encode(password, Charsets.UTF_8.name()).replace("+", "%20")
            } else ""
            val userInfo = if (pass.isNotEmpty()) "$user:$pass" else user
            val host = uri.host ?: return base
            val port = if (uri.port != -1) ":${uri.port}" else ""
            val path = uri.encodedPath ?: ""
            val query = uri.encodedQuery?.let { "?$it" } ?: ""
            "rtsp://$userInfo@$host$port$path$query"
        } catch (_: Exception) {
            base
        }
    }

    /** Plain URL without credentials (for VLC :rtsp-user / :rtsp-pwd). */
    fun getPlainRtspUrl(): String {
        val base = rtspUrl.trim()
        return try {
            val uri = android.net.Uri.parse(base)
            if (uri.userInfo != null) {
                val host = uri.host ?: return base
                val port = if (uri.port != -1) ":${uri.port}" else ""
                val path = uri.encodedPath ?: ""
                val query = uri.encodedQuery?.let { "?$it" } ?: ""
                "rtsp://$host$port$path$query"
            } else base
        } catch (_: Exception) {
            base
        }
    }

    fun hasPtz(): Boolean = isOnvif && (profileToken.isNotBlank() || onvifHost.isNotBlank())
}
