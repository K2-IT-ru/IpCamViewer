package com.example.ipcamviewer.data

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.seanproctor.onvifcamera.OnvifDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DiscoveredCamera(
    val host: String,
    val name: String,
    val manufacturer: String = "",
    val model: String = "",
    val serviceUrl: String = ""
)

/**
 * ONVIF: WS-Discovery + stream URI via library, with SOAP GetStreamUri fallback.
 */
class OnvifHelper(private val context: Context) {

    private val TAG = "OnvifHelper"

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val WS_DISCOVERY_PORT = 3702
        private const val WS_DISCOVERY_ADDRESS = "239.255.255.250"

        private fun probeMessage(types: String): String {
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
      <d:Types>$types</d:Types>
    </d:Probe>
  </e:Body>
</e:Envelope>""".trimIndent()
        }
    }

    suspend fun discoverCameras(timeoutMs: Long = 10000): List<DiscoveredCamera> =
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
                    socket.soTimeout = 400
                    socket.reuseAddress = true

                    val group = InetAddress.getByName(WS_DISCOVERY_ADDRESS)
                    val probes = listOf(
                        probeMessage("dn:NetworkVideoTransmitter"),
                        probeMessage("tdn:NetworkVideoTransmitter"),
                        probeMessage(""), // empty types — broader
                    ).map { it.toByteArray(Charsets.UTF_8) }

                    repeat(4) {
                        for (probe in probes) {
                            try {
                                socket.send(DatagramPacket(probe, probe.size, group, WS_DISCOVERY_PORT))
                            } catch (e: Exception) {
                                Log.w(TAG, "Probe send failed", e)
                            }
                        }
                        Thread.sleep(250)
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
        while (end < scopes.length && !scopes[end].isWhitespace()) end++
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
        val hostOnly = hostOrUrl
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
            .substringBefore(":")

        val endpoints = buildList {
            if (hostOrUrl.startsWith("http")) add(hostOrUrl)
            add("http://$hostOnly/onvif/device_service")
            add("http://$hostOnly:80/onvif/device_service")
            add("http://$hostOnly:8080/onvif/device_service")
            add("http://$hostOnly:8000/onvif/device_service")
            add("http://$hostOnly:8899/onvif/device_service")
        }.distinct()

        for (endpoint in endpoints) {
            // 1) library
            try {
                val device = OnvifDevice.requestDevice(
                    endpoint,
                    username.ifBlank { "" },
                    password.ifBlank { "" }
                )
                try {
                    val profiles = device.getProfiles()
                    val profile = profiles.firstOrNull() ?: continue
                    val uri = try {
                        // try with credentials flag if method exists
                        val m = device.javaClass.methods.firstOrNull {
                            it.name == "getStreamURI" && it.parameterCount == 2
                        }
                        if (m != null) m.invoke(device, profile, true) as? String
                        else device.getStreamURI(profile)
                    } catch (_: Exception) {
                        device.getStreamURI(profile)
                    }
                    if (!uri.isNullOrBlank()) {
                        val token = profileTokenOf(profile)
                        return@withContext StreamInfo(uri, token, endpoint)
                    }
                } finally {
                    try {
                        device.close()
                    } catch (_: Exception) {
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Library getStreamInfo failed for $endpoint: ${e.message}")
            }

            // 2) SOAP fallback: GetProfiles + GetStreamUri
            soapGetStream(endpoint, username, password)?.let { return@withContext it.copy(serviceUrl = endpoint) }
        }

        // 3) common RTSP path probes (HEAD not possible for RTSP; return best-guess with host)
        null
    }

    private fun profileTokenOf(profile: Any): String {
        return try {
            val m = profile.javaClass.methods.firstOrNull {
                it.name.equals("getToken", true) && it.parameterCount == 0
            }
            (m?.invoke(profile) as? String)?.takeIf { it.isNotBlank() }
                ?: run {
                    val f = profile.javaClass.fields.firstOrNull { it.name.equals("token", true) }
                    (f?.get(profile) as? String)?.takeIf { it.isNotBlank() }
                }
                ?: "Profile_1"
        } catch (_: Exception) {
            "Profile_1"
        }
    }

    private fun soapGetStream(
        deviceServiceUrl: String,
        username: String,
        password: String
    ): StreamInfo? {
        try {
            val mediaUrl = resolveMediaService(deviceServiceUrl, username, password)
                ?: deviceServiceUrl.replace("device_service", "media_service")
                    .replace("/device", "/media")

            val profilesXml = soapPost(
                mediaUrl,
                username,
                password,
                """<trt:GetProfiles xmlns:trt="http://www.onvif.org/ver10/media/wsdl"/>"""
            ) ?: return null

            val token = Regex(
                """token\s*=\s*["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(profilesXml)?.groupValues?.getOrNull(1)
                ?: return null

            val streamXml = soapPost(
                mediaUrl,
                username,
                password,
                """
                <trt:GetStreamUri xmlns:trt="http://www.onvif.org/ver10/media/wsdl">
                  <trt:StreamSetup>
                    <tt:Stream xmlns:tt="http://www.onvif.org/ver10/schema">RTP-Unicast</tt:Stream>
                    <tt:Transport xmlns:tt="http://www.onvif.org/ver10/schema">
                      <tt:Protocol>RTSP</tt:Protocol>
                    </tt:Transport>
                  </trt:StreamSetup>
                  <trt:ProfileToken>$token</trt:ProfileToken>
                </trt:GetStreamUri>
                """.trimIndent()
            ) ?: return null

            val uri = extractTag(streamXml, "Uri")
                .ifBlank {
                    Regex("""rtsp://[^\s<"']+""", RegexOption.IGNORE_CASE)
                        .find(streamXml)?.value.orEmpty()
                }
            if (uri.isBlank()) return null
            return StreamInfo(rtspUri = uri, profileToken = token, serviceUrl = deviceServiceUrl)
        } catch (e: Exception) {
            Log.w(TAG, "SOAP getStream failed: ${e.message}")
            return null
        }
    }

    private fun resolveMediaService(
        deviceUrl: String,
        username: String,
        password: String
    ): String? {
        val xml = soapPost(
            deviceUrl,
            username,
            password,
            """<tds:GetCapabilities xmlns:tds="http://www.onvif.org/ver10/device/wsdl"><tds:Category>All</tds:Category></tds:GetCapabilities>"""
        ) ?: return null
        // XAddr inside Media
        val mediaBlock = Regex(
            """<(?:\w+:)?Media[\s\S]*?</(?:\w+:)?Media>""",
            RegexOption.IGNORE_CASE
        ).find(xml)?.value ?: return null
        return extractTag(mediaBlock, "XAddr").takeIf { it.startsWith("http") }
    }

    private fun soapPost(url: String, username: String, password: String, bodyInner: String): String? {
        val security = if (username.isNotBlank()) {
            val nonceBytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
            val nonceB64 = android.util.Base64.encodeToString(nonceBytes, android.util.Base64.NO_WRAP)
            val created = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())
            val digest = MessageDigest.getInstance("SHA-1").run {
                update(nonceBytes)
                update(created.toByteArray(Charsets.UTF_8))
                update(password.toByteArray(Charsets.UTF_8))
                android.util.Base64.encodeToString(digest(), android.util.Base64.NO_WRAP)
            }
            """
            <s:Header>
              <wsse:Security xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd"
                            xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">
                <wsse:UsernameToken>
                  <wsse:Username>$username</wsse:Username>
                  <wsse:Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">$digest</wsse:Password>
                  <wsse:Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">$nonceB64</wsse:Nonce>
                  <wsu:Created>$created</wsu:Created>
                </wsse:UsernameToken>
              </wsse:Security>
            </s:Header>
            """.trimIndent()
        } else "<s:Header/>"

        val envelope = """<?xml version="1.0" encoding="UTF-8"?>
<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope">
$security
  <s:Body>
$bodyInner
  </s:Body>
</s:Envelope>"""

        val reqBuilder = Request.Builder()
            .url(url)
            .post(envelope.toRequestBody("application/soap+xml; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/soap+xml; charset=utf-8")

        if (username.isNotBlank()) {
            // some cameras want HTTP Digest/Basic in addition
            reqBuilder.header("Authorization", Credentials.basic(username, password))
        }

        val resp = http.newCall(reqBuilder.build()).execute()
        resp.use {
            if (!it.isSuccessful) {
                Log.w(TAG, "SOAP HTTP ${it.code} for $url")
                return null
            }
            return it.body?.string()
        }
    }

    /** Common vendor RTSP templates when ONVIF stream URI fails. */
    fun guessRtspUrls(host: String, username: String, password: String): List<String> {
        val auth = if (username.isNotBlank()) {
            val u = java.net.URLEncoder.encode(username, "UTF-8").replace("+", "%20")
            val p = java.net.URLEncoder.encode(password, "UTF-8").replace("+", "%20")
            "$u:$p@"
        } else ""
        return listOf(
            "rtsp://$auth$host:554/Streaming/Channels/101",
            "rtsp://$auth$host:554/Streaming/Channels/1",
            "rtsp://$auth$host:554/cam/realmonitor?channel=1&subtype=0",
            "rtsp://$auth$host:554/h264/ch1/main/av_stream",
            "rtsp://$auth$host:554/stream1",
            "rtsp://$auth$host:554/live/ch00_0",
            "rtsp://$auth$host:554/1",
            "rtsp://$auth$host:554/"
        )
    }
}
