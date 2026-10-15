package com.example.ipcamviewer.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Minimal ONVIF PTZ client using ContinuousMove / Stop.
 * Works with most Profile S cameras that expose PTZ service.
 */
class PtzController(
    private val serviceBaseUrl: String,
    private val username: String,
    private val password: String,
    private val profileToken: String = "Profile_1"
) {
    private val TAG = "PtzController"
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val soapMedia = "application/soap+xml; charset=utf-8".toMediaType()

    // Common PTZ endpoints to try
    private fun ptzEndpoints(): List<String> {
        val base = serviceBaseUrl.trimEnd('/')
        val host = try {
            android.net.Uri.parse(if (base.startsWith("http")) base else "http://$base").let {
                "${it.host}${if (it.port != -1 && it.port != 80) ":${it.port}" else ""}"
            }
        } catch (_: Exception) {
            base.removePrefix("http://").removePrefix("https://").substringBefore("/")
        }
        return listOf(
            "http://$host/onvif/ptz_service",
            "http://$host/onvif/PTZ",
            "http://$host/onvif/ptz",
            base.replace("device_service", "ptz_service"),
            base.replace("device_service", "PTZ"),
            "http://$host/onvif/device_service"
        ).distinct()
    }

    /**
     * Continuous move.
     * @param pan  -1.0 .. 1.0 (left/right)
     * @param tilt -1.0 .. 1.0 (down/up)
     * @param zoom -1.0 .. 1.0 (out/in)
     */
    suspend fun continuousMove(pan: Float, tilt: Float, zoom: Float = 0f): Boolean =
        withContext(Dispatchers.IO) {
            val body = """
                <tptz:ContinuousMove xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl">
                    <tptz:ProfileToken>$profileToken</tptz:ProfileToken>
                    <tptz:Velocity>
                        <tt:PanTilt x="$pan" y="$tilt" xmlns:tt="http://www.onvif.org/ver10/schema"/>
                        <tt:Zoom x="$zoom" xmlns:tt="http://www.onvif.org/ver10/schema"/>
                    </tptz:Velocity>
                </tptz:ContinuousMove>
            """.trimIndent()
            sendSoap("http://www.onvif.org/ver20/ptz/wsdl/ContinuousMove", body)
        }

    suspend fun stop(): Boolean = withContext(Dispatchers.IO) {
        val body = """
            <tptz:Stop xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl">
                <tptz:ProfileToken>$profileToken</tptz:ProfileToken>
                <tptz:PanTilt>true</tptz:PanTilt>
                <tptz:Zoom>true</tptz:Zoom>
            </tptz:Stop>
        """.trimIndent()
        sendSoap("http://www.onvif.org/ver20/ptz/wsdl/Stop", body)
    }

    private fun sendSoap(action: String, bodyInner: String): Boolean {
        val envelope = buildEnvelope(bodyInner)
        for (url in ptzEndpoints()) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/soap+xml; charset=utf-8")
                    .addHeader("SOAPAction", "\"$action\"")
                    .post(envelope.toRequestBody(soapMedia))
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        Log.d(TAG, "PTZ OK via $url")
                        return true
                    }
                    // Some cameras return 500 with SOAP fault but still move; treat 4xx as fail
                    if (response.code in 200..399) return true
                    Log.w(TAG, "PTZ $url -> ${response.code}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "PTZ endpoint $url failed: ${e.message}")
            }
        }
        return false
    }

    private fun buildEnvelope(bodyInner: String): String {
        val security = if (username.isNotBlank()) {
            val nonce = UUID.randomUUID().toString().replace("-", "").take(16)
            val nonceBytes = nonce.toByteArray(Charsets.UTF_8)
            val created = isoUtcNow()
            val digest = passwordDigest(nonceBytes, created, password)
            val nonceB64 = android.util.Base64.encodeToString(nonceBytes, android.util.Base64.NO_WRAP)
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
        } else {
            ""
        }

        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
                        xmlns:tds="http://www.onvif.org/ver10/device/wsdl"
                        xmlns:tt="http://www.onvif.org/ver10/schema">
                $security
                <s:Body>
                    $bodyInner
                </s:Body>
            </s:Envelope>
        """.trimIndent()
    }

    private fun passwordDigest(nonce: ByteArray, created: String, password: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(nonce)
        md.update(created.toByteArray(Charsets.UTF_8))
        md.update(password.toByteArray(Charsets.UTF_8))
        return android.util.Base64.encodeToString(md.digest(), android.util.Base64.NO_WRAP)
    }

    private fun isoUtcNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    companion object {
        fun fromCamera(camera: Camera): PtzController? {
            if (!camera.isOnvif) return null
            val base = camera.onvifServiceUrl.ifBlank {
                if (camera.onvifHost.isNotBlank()) "http://${camera.onvifHost}/onvif/device_service"
                else return null
            }
            return PtzController(
                serviceBaseUrl = base,
                username = camera.username,
                password = camera.password,
                profileToken = camera.profileToken.ifBlank { "Profile_1" }
            )
        }
    }
}
