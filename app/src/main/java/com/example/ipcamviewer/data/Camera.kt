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

    fun getPlainRtspUrl(): String {
        val base = rtspUrl.trim()
        if (hasPathCredentials()) return base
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

    /** Candidate RTSP URLs to try (Techage/XM first). */
    fun playCandidates(): List<String> {
        val out = linkedSetOf<String>()
        val primary = rtspUrl.trim()
        if (primary.isNotBlank()) out.add(primary)

        val host = onvifHost.ifBlank {
            try {
                android.net.Uri.parse(primary).host ?: ""
            } catch (_: Exception) {
                ""
            }
        }.ifBlank {
            primary.removePrefix("rtsp://").substringBefore("/").substringBefore(":")
        }

        if (host.isNotBlank()) {
            val u = username.ifBlank { "admin" }
            val p = password
            // Underscore form — more reliable on Android Uri/VLC
            out.add(techageRtspUnderscore(host, u, p, 1, 0))
            out.add(techageRtspUnderscore(host, u, p, 1, 1))
            out.add(techageRtspUnderscore(host, u, p, 1, 0, withRealStream = false))
            out.add(techageRtsp(host, u, p, 1, 0))
            out.add(techageRtsp(host, u, p, 1, 1))
            out.add("rtsp://$host:554/user=${u}_password=${p}_channel=1_stream=0.sdp")
            out.add("rtsp://$host:554/onvif1")
            out.add("rtsp://$host:554/1")
            if (u.isNotBlank()) {
                out.add("rtsp://$u:$p@$host:554/1")
                out.add("rtsp://$u:$p@$host:554/cam/realmonitor?channel=1&subtype=0")
            }
        }

        if (!hasPathCredentials() && username.isNotBlank()) {
            out.add(getAuthenticatedRtspUrl())
            out.add(getPlainRtspUrl())
        }

        return out.filter { it.startsWith("rtsp://") }.distinct()
    }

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
