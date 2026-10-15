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
 * ONVIF helper: WS-Discovery via UDP multicast + stream URI via OnvifDevice.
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

                    repeat(3) {
                        try {
                            socket.send(DatagramPacket(probe, probe.size, group, WS_DISCOVERY_PORT))
                        } catch (e: Exception) {
                            Log.w(TAG, "Probe send failed", e)
                        }
                        try {
                            NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
                                if (!nif.isUp || nif.isLoopback) return@forEach
                                nif.inetAddresses.toList().forEach { addr ->
                                    if (addr is java.net.Inet4Address) {
                                        try {
                                            socket.send(
                                                DatagramPacket(
                                                    probe,
                                                    probe.size,
                                                    InetSocketAddress(group, WS_DISCOVERY_PORT)
                                                )
                                            )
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

    private fun extractTag(xml: String, tag: String): String {
        val open = xml.indexOf("<$tag", ignoreCase = true)
        if (open < 0) {
            // namespaced: <wsd:XAddrs
            val idx = xml.indexOf(":$tag", ignoreCase = true)
            if (idx < 0) return ""
            val start = xml.indexOf('>', idx) + 1
            if (start <= 0) return ""
            val end = xml.indexOf("<", start)
            if (end < 0) return ""
            return xml.substring(start, end).trim()
        }
        val start = xml.indexOf('>', open) + 1
        if (start <= 0) return ""
        val end = xml.indexOf("<", start)
        if (end < 0) return ""
        return xml.substring(start, end).trim()
    }

    private fun parseProbeMatch(xml: String, sourceIp: String?): DiscoveredCamera? {
        val xaddrs = extractTag(xml, "XAddrs")
        val urls = xaddrs.split(' ', '\t', '\n', '\r')
            .map { it.trim() }
            .filter { it.startsWith("http") }

        val primary = urls.firstOrNull()
            ?: sourceIp?.let { "http://$it/onvif/device_service" }
            ?: return null

        val host = try {
            android.net.Uri.parse(primary).host
                ?: primary.removePrefix("http://").removePrefix("https://")
                    .substringBefore("/").substringBefore(":")
        } catch (_: Exception) {
            sourceIp ?: return null
        }

        val scopes = extractTag(xml, "Scopes")
        val name = extractScopeValue(scopes, "name") ?: host
        val manufacturer = extractScopeValue(scopes, "hardware") ?: ""

        return DiscoveredCamera(
            host = host,
            name = name,
            manufacturer = manufacturer,
            serviceUrl = primary
        )
    }

    private fun extractScopeValue(scopes: String, key: String): String? {
        val marker = "onvif://www.onvif.org/$key/"
        val idx = scopes.indexOf(marker)
        if (idx < 0) return null
        val start = idx + marker.length
        var end = start
        while (end < scopes.length && !scopes[end].isWhitespace()) {
            end++
        }
        if (end <= start) return null
        return scopes.substring(start, end).replace("%20", " ")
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
                    val m = profile.javaClass.methods.firstOrNull {
                        it.name == "getToken" && it.parameterCount == 0
                    }
                    (m?.invoke(profile) as? String)?.takeIf { it.isNotBlank() } ?: "Profile_1"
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
