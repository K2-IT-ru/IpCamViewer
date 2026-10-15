package com.example.ipcamviewer.data

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.seanproctor.onvifcamera.OnvifDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredCamera(
    val host: String,
    val name: String,
    val manufacturer: String = "",
    val model: String = "",
    val serviceUrl: String = ""
)

/**
 * ONVIF helper: WS-Discovery implemented locally (UDP multicast),
 * stream URI via com.seanproctor:onvifcamera OnvifDevice.
 *
 * Note: published onvifcamera artifacts do not expose OnvifDiscoveryManager
 * despite README examples — discovery is done here with DatagramSocket.
 */
class OnvifHelper(private val context: Context) {

    private val TAG = "OnvifHelper"

    companion object {
        private const val WS_DISCOVERY_PORT = 3702
        private const val WS_DISCOVERY_ADDRESS = "239.255.255.250"

        private fun probeMessage(): String {
            val messageId = "uuid:${UUID.randomUUID()}"
            return """<?xml version="1.0" encoding="UTF-8"?>
<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope"
    xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing"
    xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery"
    xmlns:dn="http://www.onvif.org/ver10/network/wsdl">
  <e:Header>
    <w:MessageID>$messageId</w:MessageID>
    <w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>
    <w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action>
  </e:Header>
  <e:Body>
    <d:Probe>
      <d:Types>dn:NetworkVideoTransmitter</d:Types>
    </d:Probe>
  </e:Body>
</e:Envelope>""".trimIndent()
        }
    }

    suspend fun discoverCameras(timeoutMs: Long = 8000): List<DiscoveredCamera> =
        withContext(Dispatchers.IO) {
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val multicastLock = wifiManager.createMulticastLock("onvif_discovery")
            multicastLock.setReferenceCounted(true)
            multicastLock.acquire()

            val found = ConcurrentHashMap<String, DiscoveredCamera>()

            try {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 500
                    socket.reuseAddress = true

                    val probe = probeMessage().toByteArray(Charsets.UTF_8)
                    val group = InetAddress.getByName(WS_DISCOVERY_ADDRESS)

                    // Send probe a few times (WS-Discovery retransmission)
                    repeat(3) {
                        try {
                            val packet = DatagramPacket(probe, probe.size, group, WS_DISCOVERY_PORT)
                            socket.send(packet)
                        } catch (e: Exception) {
                            Log.w(TAG, "Probe send failed", e)
                        }
                        // Also try binding interfaces
                        try {
                            NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
                                if (!nif.isUp || nif.isLoopback) return@forEach
                                nif.inetAddresses.toList().forEach { addr ->
                                    if (addr is java.net.Inet4Address) {
                                        try {
                                            val p = DatagramPacket(
                                                probe, probe.size,
                                                InetSocketAddress(group, WS_DISCOVERY_PORT)
                                            )
                                            socket.send(p)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        }
                        Thread.sleep(200)
                    }

                    val buf = ByteArray(64 * 1024)
                    val deadline = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            val packet = DatagramPacket(buf, buf.size)
                            socket.receive(packet)
                            val xml = String(packet.data, 0, packet.length, Charsets.UTF_8)
                            parseProbeMatch(xml, packet.address.hostAddress)?.let { cam ->
                                found.putIfAbsent(cam.host, cam)
                            }
                        } catch (_: SocketTimeoutException) {
                            // continue until deadline
                        } catch (e: Exception) {
                            Log.w(TAG, "Receive error", e)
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

    private fun parseProbeMatch(xml: String, sourceIp: String?): DiscoveredCamera? {
        // Extract XAddrs / service URLs from ProbeMatch
        val xaddrs = Regex(
            """<(?:\w+:)?XAddrs[^>]*>([^<]+)</(?:\w+:)?XAddrs>""",
            RegexOption.IGNORE_CASE
        ).find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val urls = xaddrs.split(Regex("\\s+")).filter { it.startsWith("http") }
        val primary = urls.firstOrNull() ?: sourceIp?.let { "http://$it/onvif/device_service" }
            ?: return null

        val host = try {
            android.net.Uri.parse(primary).host
                ?: primary.removePrefix("http://").removePrefix("https://")
                    .substringBefore("/").substringBefore(":")
        } catch (_: Exception) {
            sourceIp ?: return null
        }

        val scopes = Regex(
            """<(?:\w+:)?Scopes[^>]*>([^<]+)</(?:\w+:)?Scopes>""",
            RegexOption.IGNORE_CASE
        ).find(xml)?.groupValues?.getOrNull(1).orEmpty()

        val name = Regex("onvif://www\.onvif\.org/name/([^\\s]+)")
            .find(scopes)?.groupValues?.getOrNull(1)
            ?.replace("%20", " ")
            ?: host

        val manufacturer = Regex("onvif://www\.onvif\.org/hardware/([^\\s]+)")
            .find(scopes)?.groupValues?.getOrNull(1)
            ?.replace("%20", " ")
            ?: ""

        return DiscoveredCamera(
            host = host,
            name = name,
            manufacturer = manufacturer,
            serviceUrl = primary
        )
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

            val device = OnvifDevice.requestDevice(
                endpoint,
                username.ifBlank { "" },
                password.ifBlank { "" }
            )

            try {
                val profiles = device.getProfiles()
                val profile = profiles.firstOrNull { p ->
                    try {
                        p.encoding != null
                    } catch (_: Exception) {
                        true
                    }
                } ?: profiles.firstOrNull() ?: return@withContext null

                val uri = device.getStreamURI(profile)
                val token = try {
                    // token may be a property on MediaProfile depending on library version
                    val m = profile.javaClass.methods.firstOrNull {
                        it.name == "getToken" && it.parameterCount == 0
                    }
                    (m?.invoke(profile) as? String)?.takeIf { it.isNotBlank() }
                        ?: "Profile_1"
                } catch (_: Exception) {
                    "Profile_1"
                }

                StreamInfo(
                    rtspUri = uri,
                    profileToken = token,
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
