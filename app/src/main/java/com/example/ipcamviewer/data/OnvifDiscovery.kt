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
import kotlin.time.Duration.Companion.seconds

data class DiscoveredCamera(
    val host: String,
    val name: String,
    val manufacturer: String = "",
    val model: String = "",
    val serviceUrl: String = ""
)

class OnvifHelper(private val context: Context) {

    private val TAG = "OnvifHelper"

    /**
     * Discover ONVIF cameras on the local network.
     * Requires CHANGE_WIFI_MULTICAST_STATE permission.
     * OnvifDiscoveryManager(context) acquires MulticastLock internally on Android.
     */
    suspend fun discoverCameras(timeoutMs: Long = 8000): List<DiscoveredCamera> = withContext(Dispatchers.IO) {
        // Extra MulticastLock for reliability on some devices
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val multicastLock = wifiManager.createMulticastLock("onvif_discovery")
        multicastLock.setReferenceCounted(true)
        multicastLock.acquire()

        try {
            val discovery = OnvifDiscoveryManager(context)
            val found = mutableMapOf<String, DiscoveredCamera>()

            withTimeoutOrNull(timeoutMs) {
                discovery.discoverDevices()
                    .catch { e ->
                        Log.e(TAG, "Discovery error", e)
                    }
                    .collect { devices ->
                        devices.forEach { device ->
                            // Prefer the address the reply came from
                            val addresses = device.addresses
                            val primary = addresses?.firstOrNull()?.toString()
                                ?: device.hostName
                                ?: return@forEach

                            val host = try {
                                val uri = android.net.Uri.parse(primary)
                                uri.host ?: primary
                            } catch (_: Exception) {
                                primary
                            }

                            if (!found.containsKey(host)) {
                                found[host] = DiscoveredCamera(
                                    host = host,
                                    name = device.name ?: host,
                                    manufacturer = device.manufacturer ?: "",
                                    model = device.model ?: "",
                                    serviceUrl = primary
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
            if (multicastLock.isHeld) {
                multicastLock.release()
            }
        }
    }

    data class StreamInfo(
        val rtspUri: String,
        val profileToken: String = "",
        val serviceUrl: String = ""
    )

    /**
     * Connect to ONVIF device and get RTSP stream URI + profile token for PTZ.
     */
    suspend fun getStreamInfo(
        hostOrUrl: String,
        username: String,
        password: String
    ): StreamInfo? = withContext(Dispatchers.IO) {
        try {
            val endpoint = when {
                hostOrUrl.startsWith("http") -> hostOrUrl
                hostOrUrl.contains("/onvif") -> "http://$hostOrUrl"
                else -> "http://$hostOrUrl/onvif/device_service"
            }

            val device = if (username.isBlank()) {
                OnvifDevice.requestDevice(endpoint)
            } else {
                OnvifDevice.requestDevice(endpoint, username, password)
            }

            try {
                val profiles = device.getProfiles()
                val profile = profiles.firstOrNull { it.encoding != null }
                    ?: profiles.firstOrNull()
                    ?: return@withContext null

                val uri = device.getStreamURI(profile) ?: return@withContext null
                // token field name may vary by library version
                val token = try {
                    profile.token ?: profile.toString().substringAfter("token=").substringBefore(",")
                } catch (_: Exception) {
                    "Profile_1"
                }
                StreamInfo(
                    rtspUri = uri,
                    profileToken = token.ifBlank { "Profile_1" },
                    serviceUrl = endpoint
                )
            } finally {
                device.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get stream info from $hostOrUrl", e)
            null
        }
    }
}
