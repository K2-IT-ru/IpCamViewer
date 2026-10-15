package com.example.ipcamviewer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
// PlayerEngine is in same package

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cameras")

class CameraRepository(private val context: Context) {

    private val CAMERAS_KEY = stringPreferencesKey("cameras_list")

    val cameras: Flow<List<Camera>> = context.dataStore.data.map { prefs ->
        val json = prefs[CAMERAS_KEY] ?: "[]"
        parseCameras(json)
    }

    suspend fun addCamera(camera: Camera) {
        context.dataStore.edit { prefs ->
            val current = parseCameras(prefs[CAMERAS_KEY] ?: "[]").toMutableList()
            current.add(camera)
            prefs[CAMERAS_KEY] = serializeCameras(current)
        }
    }

    suspend fun removeCamera(id: String) {
        context.dataStore.edit { prefs ->
            val current = parseCameras(prefs[CAMERAS_KEY] ?: "[]").toMutableList()
            current.removeAll { it.id == id }
            prefs[CAMERAS_KEY] = serializeCameras(current)
        }
    }

    suspend fun updateCamera(camera: Camera) {
        context.dataStore.edit { prefs ->
            val current = parseCameras(prefs[CAMERAS_KEY] ?: "[]").toMutableList()
            val index = current.indexOfFirst { it.id == camera.id }
            if (index >= 0) {
                current[index] = camera
                prefs[CAMERAS_KEY] = serializeCameras(current)
            }
        }
    }

    private fun serializeCameras(list: List<Camera>): String {
        val arr = JSONArray()
        list.forEach { cam ->
            arr.put(JSONObject().apply {
                put("id", cam.id)
                put("name", cam.name)
                put("rtspUrl", cam.rtspUrl)
                put("username", cam.username)
                put("password", cam.password)
                put("isOnvif", cam.isOnvif)
                put("onvifHost", cam.onvifHost)
                put("profileToken", cam.profileToken)
                put("onvifServiceUrl", cam.onvifServiceUrl)
                put("playerEngine", cam.playerEngine.name)
            })
        }
        return arr.toString()
    }

    private fun parseCameras(json: String): List<Camera> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                Camera(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    rtspUrl = obj.optString("rtspUrl"),
                    username = obj.optString("username"),
                    password = obj.optString("password"),
                    isOnvif = obj.optBoolean("isOnvif"),
                    onvifHost = obj.optString("onvifHost"),
                    profileToken = obj.optString("profileToken"),
                    onvifServiceUrl = obj.optString("onvifServiceUrl"),
                    playerEngine = try {
                        PlayerEngine.valueOf(obj.optString("playerEngine", "VLC"))
                    } catch (_: Exception) {
                        PlayerEngine.VLC
                    }
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
