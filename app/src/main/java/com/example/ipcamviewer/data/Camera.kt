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
    fun hasPathCredentials(): Boolean {
        val path = rtspUrl.lowercase()
        return path.contains("user=") && path.contains("password=")
    }

    fun getAuthenticatedRtspUrl(): String {
        val base = rtspUrl.trim()
        if (hasPathCredentials()) return base
        if (username.isBlank()) return base
        if (base.contains("@")) return base
        return try {
            val uri = android.net.Uri.parse(base)
            val user = URLEncoder.encode(username, Charsets.UTF_8.name()).replace("+", "%20")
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

    fun hostOrNull(): String? {
        onvifHost.trim().takeIf { it.isNotEmpty() }?.let {
            return it.substringBefore(":")
        }
        return try {
            android.net.Uri.parse(rtspUrl.trim()).host
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Playback URLs — Techage/Xiongmai stable paths preferred over one-shot ONVIF GetStreamUri.
     * Grid uses substream (1); fullscreen main (0) then sub.
     */
    fun playUrls(fullScreen: Boolean): List<String> {
        val list = linkedSetOf<String>()
        val host = hostOrNull()
        val u = username.ifBlank { "admin" }
        val p = password

        if (host != null) {
            if (fullScreen) {
                list.add(techageRtspUnderscore(host, u, p, 1, 0))
                list.add(techageRtsp(host, u, p, 1, 0))
                list.add(techageRtspUnderscore(host, u, p, 1, 1))
                list.add(techageRtsp(host, u, p, 1, 1))
            } else {
                list.add(techageRtspUnderscore(host, u, p, 1, 1))
                list.add(techageRtsp(host, u, p, 1, 1))
                list.add(techageRtspUnderscore(host, u, p, 1, 0))
            }
            list.add("rtsp://$host:554/onvif1")
            list.add("rtsp://$host:554/1")
        }

        // Stored URL last (may be expired ONVIF session URI)
        val raw = rtspUrl.trim()
        if (raw.startsWith("rtsp://")) {
            list.add(raw)
            if (!raw.contains("@") && !raw.contains("user=") && username.isNotBlank()) {
                list.add(getAuthenticatedRtspUrl())
            }
        }

        return list.filter { it.startsWith("rtsp://") }.toList()
    }

    fun resolvePlayUrl(fullScreen: Boolean): String =
        playUrls(fullScreen).firstOrNull() ?: rtspUrl.trim()

    fun hasPtz(): Boolean = isOnvif && (profileToken.isNotBlank() || onvifHost.isNotBlank())

    companion object {
        fun techageRtsp(
            host: String,
            username: String = "admin",
            password: String = "",
            channel: Int = 1,
            stream: Int = 0,
            port: Int = 554
        ): String {
            val h = host.trim().removePrefix("http://").removePrefix("https://")
                .substringBefore("/").substringBefore(":")
            val u = username.ifBlank { "admin" }
            return "rtsp://$h:$port/user=$u&password=$password&channel=$channel&stream=$stream.sdp?real_stream"
        }

        fun techageRtspUnderscore(
            host: String,
            username: String = "admin",
            password: String = "",
            channel: Int = 1,
            stream: Int = 0,
            port: Int = 554,
            withRealStream: Boolean = true
        ): String {
            val h = host.trim().removePrefix("http://").removePrefix("https://")
                .substringBefore("/").substringBefore(":")
            val u = username.ifBlank { "admin" }
            val base =
                "rtsp://$h:$port/user=${u}_password=${password}_channel=${channel}_stream=${stream}.sdp"
            return if (withRealStream) "$base?real_stream" else base
        }
    }
}
