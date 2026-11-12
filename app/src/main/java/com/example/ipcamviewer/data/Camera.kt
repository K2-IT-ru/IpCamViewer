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

    /** Replace stream index in Techage/XM style URLs. */
    fun urlForStreamIndex(stream: Int): String {
        val base = rtspUrl.trim()
        if (base.isEmpty()) return base
        var out = base
        out = out.replace("_stream=0", "_stream=$stream")
        out = out.replace("_stream=1", "_stream=$stream")
        out = out.replace("stream=0.sdp", "stream=$stream.sdp")
        out = out.replace("stream=1.sdp", "stream=$stream.sdp")
        out = out.replace("&stream=0", "&stream=$stream")
        out = out.replace("&stream=1", "&stream=$stream")
        out = out.replace("subtype=0", "subtype=$stream")
        out = out.replace("subtype=1", "subtype=$stream")
        return out
    }

    private fun finalizeUrl(url: String): String {
        val u = url.trim()
        if (u.isEmpty()) return u
        return when {
            u.contains("user=") || u.contains("@") -> u
            username.isNotBlank() -> copy(rtspUrl = u).getAuthenticatedRtspUrl()
            else -> u
        }
    }

    /** Grid: substream. */
    fun previewUrl(): String = finalizeUrl(urlForStreamIndex(1))

    /** Fullscreen: prefer sub if main is unreliable; main first in candidates. */
    fun mainStreamUrl(): String = finalizeUrl(urlForStreamIndex(0))

    fun playUrlCandidates(fullScreen: Boolean): List<String> {
        val main = mainStreamUrl()
        val sub = previewUrl()
        val raw = finalizeUrl(rtspUrl.trim())
        val list = ArrayList<String>()
        if (fullScreen) {
            // Prefer sub first — user reports main often fails on Techage
            if (sub.isNotBlank()) list.add(sub)
            if (main.isNotBlank() && main != sub) list.add(main)
            if (raw.isNotBlank() && raw != sub && raw != main) list.add(raw)
        } else {
            if (sub.isNotBlank()) list.add(sub)
            if (raw.isNotBlank() && raw != sub) list.add(raw)
        }
        return list.filter { it.startsWith("rtsp://") }.distinct()
    }

    fun resolvePlayUrl(fullScreen: Boolean): String {
        return playUrlCandidates(fullScreen).firstOrNull() ?: rtspUrl.trim()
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
