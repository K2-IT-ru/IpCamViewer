package com.example.ipcamviewer.data

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.seanproctor.onvifcamera.OnvifDevice
import com.seanproctor.onvifcamera.OnvifDiscoveryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class DiscoveredCamera(
    val host: String,
    val name: String,
    val manufacturer: String = "",
    val model: String = "",
    val serviceUrl: String = ""
)

class OnvifHelper(private val context: Context) {

    private val TAG = "OnvifHelper"

    suspend fun discoverCameras(timeoutMs: Long = 8000): List<DiscoveredCamera> =
        withContext(Dispatchers.IO) {
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val multicastLock = wifiManager.createMulticastLock("onvif_discovery")
            multicastLock.setReferenceCounted(true)
            multicastLock.acquire()

            try {
                // Android: pass Context for multicast lock inside the library
                val discovery = OnvifDiscoveryManager(context)
                val found = linkedMapOf<String, DiscoveredCamera>()

                withTimeoutOrNull(timeoutMs) {
                    discovery.discoverDevices()
                        .catch { e -> Log.e(TAG, "Discovery error", e) }
                        .collect { devices ->
                            for (device in devices) {
                                val primary = try {
                                    device.addresses.firstOrNull()?.toString()
                                } catch (_: Throwable) {
                                    null
                                } ?: continue

                                val host = extractHost(primary) ?: continue
                                if (host !in found) {
                                    found[host] = DiscoveredCamera(
                                        host = host,
                                        name = host,
                                        serviceUrl = if (primary.startsWith("http")) primary
                                        else "http://$host/onvif/device_service"
                                    )
                                }
                            }
                        }
                }
                found.values.toList()
            } catch (e: Exception) {
                Log.e(TAG, "Discovery failed", e)
                emptyList()
            } finally {
                if (multicastLock.isHeld) multicastLock.release()
            }
        }

    private fun extractHost(primary: String): String? {
        return try {
            val withScheme = if (primary.startsWith("http")) primary else "http://$primary"
            android.net.Uri.parse(withScheme).host
                ?: primary.removePrefix("http://").removePrefix("https://")
                    .substringBefore("/").substringBefore(":")
        } catch (_: Exception) {
            null
        }
    }

    data class StreamInfo(
        val rtspUri: String,
        val profileToken: String = "",
        val serviceUrl: String = ""
    )

    suspend fun getStreamInfo(
        hostOrUrl: String,
        username: String,
        password: String
    ): StreamInfo? = withContext(Dispatchers.IO) {
        try {
            val hostOnly = hostOrUrl
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore("/")

            val endpoint = when {
                hostOrUrl.startsWith("http") -> hostOrUrl
                else -> "http://$hostOnly/onvif/device_service"
            }

            // 3.x API: URL + username + password (use empty strings if none)
            val device = OnvifDevice.requestDevice(
                endpoint,
                username.ifBlank { "" },
                password.ifBlank { "" }
            )

            try {
                val profiles = device.getProfiles()
                val profile = profiles.firstOrNull { it.encoding != null }
                    ?: profiles.firstOrNull()
                    ?: return@withContext null

                val uri = device.getStreamURI(profile)
                val token = try {
                    profile.token
                } catch (_: Exception) {
                    "Profile_1"
                }

                StreamInfo(
                    rtspUri = uri,
                    profileToken = token.ifBlank { "Profile_1" },
                    serviceUrl = endpoint
                )
            } finally {
                try {
                    device.close()
                } catch (_: Exception) {
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get stream info from $hostOrUrl", e)
            null
        }
    }
}
