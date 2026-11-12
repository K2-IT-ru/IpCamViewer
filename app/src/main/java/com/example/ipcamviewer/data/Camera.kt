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

    /** stream=0 main, stream=1 sub (Techage/XM). */
    fun urlForStreamIndex(stream: Int): String {
        val base = rtspUrl.trim()
        if (base.isEmpty()) return base
        var out = base
        out = out.replace(Regex("([?&]stream=)\d+"), "$1$stream")
        out = out.replace(Regex("(stream=)\d+(\.sdp)"), "$1$stream$2")
        out = out.replace(Regex("(_stream=)\d+"), "$1$stream")
        out = out.replace(Regex("(subtype=)\d+"), "$1$stream")
        // ONVIF / generic: /Streaming/Channels/101 main, 102 sub (Hik-style)
        out = out.replace(Regex("/Channels/(\d)01"), "/Channels/$1" + if (stream == 0) "01" else "02")
        out = out.replace(Regex("/Channels/(\d)02"), "/Channels/$1" + if (stream == 0) "01" else "02")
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

    fun previewUrl(): String = finalizeUrl(urlForStreamIndex(1))

    fun mainStreamUrl(): String = finalizeUrl(urlForStreamIndex(0))

    /**
     * URLs to try in order.
     * Preview: sub first (light).
     * Fullscreen: main first, then sub if main fails (common on Techage H.265 main).
     */
    fun playUrlCandidates(fullScreen: Boolean): List<String> {
        val main = mainStreamUrl()
        val sub = previewUrl()
        val raw = finalizeUrl(rtspUrl.trim())
        val list = linkedSetOf<String>()
        if (fullScreen) {
            list.add(main)
            if (sub != main) list.add(sub)
            if (raw.isNotBlank()) list.add(raw)
            // Extra Techage variants for main
            hostHint()?.let { h ->
                val u = username.ifBlank { "admin" }
                list.add(techageRtspUnderscore(h, u, password, 1, 0))
                list.add(techageRtsp(h, u, password, 1, 0))
                list.add(techageRtspUnderscore(h, u, password, 1, 1))
            }
        } else {
            list.add(sub)
            if (raw.isNotBlank() && raw != sub) list.add(raw)
        }
        return list.filter { it.startsWith("rtsp://") }.distinct()
    }

    private fun hostHint(): String? {
        onvifHost.trim().takeIf { it.isNotEmpty() }?.let { return it.substringBefore(":") }
        return try {
            android.net.Uri.parse(rtspUrl).host
        } catch (_: Exception) {
            null
        }
    }

    fun resolvePlayUrl(fullScreen: Boolean): String =
        playUrlCandidates(fullScreen).firstOrNull() ?: rtspUrl.trim()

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
