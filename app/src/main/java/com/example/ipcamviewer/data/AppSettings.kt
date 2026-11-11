package com.example.ipcamviewer.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsStore by preferencesDataStore("app_settings")

class AppSettings(private val context: Context) {
    private val GO2RTC_KEY = stringPreferencesKey("go2rtc_base")

    /** e.g. http://192.168.88.10:1984 or rtsp://192.168.88.10:8554 */
    val go2rtcBase: Flow<String> = context.appSettingsStore.data.map { prefs ->
        prefs[GO2RTC_KEY].orEmpty()
    }

    suspend fun setGo2rtcBase(value: String) {
        context.appSettingsStore.edit { prefs ->
            prefs[GO2RTC_KEY] = value.trim().trimEnd('/')
        }
    }

    companion object {
        /** Build playback URL for a go2rtc stream name. */
        fun streamUrl(base: String, streamName: String): String {
            val b = base.trim().trimEnd('/')
            val name = streamName.trim().trimStart('/')
            if (b.isEmpty() || name.isEmpty()) return ""
            return when {
                b.startsWith("rtsp://", ignoreCase = true) -> "$b/$name"
                b.startsWith("http://", ignoreCase = true) ||
                    b.startsWith("https://", ignoreCase = true) -> {
                    // prefer RTSP port 8554 derived from host
                    val host = android.net.Uri.parse(b).host ?: return "$b/api/stream.mp4?src=$name"
                    val port = android.net.Uri.parse(b).port.let { if (it > 0) it else 1984 }
                    if (port == 1984) {
                        "rtsp://$host:8554/$name"
                    } else {
                        "rtsp://$host:$port/$name"
                    }
                }
                else -> {
                    // bare host or host:port
                    val hostPort = b.removePrefix("http://").removePrefix("https://").removePrefix("rtsp://")
                    if (hostPort.contains(":")) {
                        val host = hostPort.substringBefore(":")
                        "rtsp://$host:8554/$name"
                    } else {
                        "rtsp://$hostPort:8554/$name"
                    }
                }
            }
        }
    }
}
