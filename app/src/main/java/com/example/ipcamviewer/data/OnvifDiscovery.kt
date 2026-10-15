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
                val discovery = OnvifDiscoveryManager(context)
                val found = linkedMapOf<String, DiscoveredCamera>()

                withTimeoutOrNull(timeoutMs) {
                    discovery.discoverDevices()
                        .catch { e -> Log.e(TAG, "Discovery error", e) }
                        .collect { devices ->
                            for (device in devices) {
                                val primary = try {
                                    val addrs = device.addresses
                                    addrs?.firstOrNull()?.toString()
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
                .substringBefore(":")

            val device = if (username.isBlank()) {
                OnvifDevice.requestDevice(hostOnly)
            } else {
                OnvifDevice.requestDevice(hostOnly, username, password)
            }

            val profiles = device.getProfiles()
            if (profiles.isEmpty()) return@withContext null
            val profile = profiles.first()

            val uri: String? = try {
                val methods = device.javaClass.methods.filter { it.name == "getStreamURI" }
                var result: String? = null
                for (m in methods) {
                    try {
                        result = when (m.parameterCount) {
                            1 -> m.invoke(device, profile) as? String
                            2 -> m.invoke(device, profile, true) as? String
                            else -> null
                        }
                        if (!result.isNullOrBlank()) break
                    } catch (_: Throwable) {
                    }
                }
                result
            } catch (_: Throwable) {
                null
            }

            if (uri.isNullOrBlank()) return@withContext null

            val token = try {
                val getToken = profile.javaClass.methods
                    .firstOrNull { it.name == "getToken" && it.parameterCount == 0 }
                (getToken?.invoke(profile) as? String)?.takeIf { it.isNotBlank() } ?: "Profile_1"
            } catch (_: Exception) {
                "Profile_1"
            }

            try {
                device.javaClass.methods
                    .firstOrNull { it.name == "close" && it.parameterCount == 0 }
                    ?.invoke(device)
            } catch (_: Exception) {
            }

            StreamInfo(
                rtspUri = uri,
                profileToken = token,
                serviceUrl = "http://$hostOnly/onvif/device_service"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get stream info from $hostOrUrl", e)
            null
        }
    }
}
