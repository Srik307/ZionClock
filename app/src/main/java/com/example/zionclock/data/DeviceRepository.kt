package com.example.zionclock.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

val Context.dataStore by preferencesDataStore(name = "devices_prefs")

class DeviceRepository(private val context: Context) {
    companion object {
        private val DEVICES_KEY = stringPreferencesKey("devices_list")
    }

    val devices: Flow<List<Device>> = context.dataStore.data.map { prefs ->
        val devicesJson = prefs[DEVICES_KEY] ?: "[]"
        parseDevices(devicesJson)
    }

    suspend fun addDevice(device: Device) {
        context.dataStore.edit { prefs ->
            val currentDevices = mutableListOf<Device>()
            val devicesJson = prefs[DEVICES_KEY] ?: "[]"
            currentDevices.addAll(parseDevices(devicesJson))
            currentDevices.add(device)
            prefs[DEVICES_KEY] = serializeDevices(currentDevices)
        }
    }

    private fun parseDevices(json: String): List<Device> {
        return try {
            val array = JSONArray(json)
            val devices = mutableListOf<Device>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                devices.add(
                    Device(
                        id = obj.getString("id"),
                        ssid = obj.getString("ssid"),
                        password = obj.getString("password"),
                        city = obj.getString("city"),
                        latitude = obj.getDouble("latitude"),
                        longitude = obj.getDouble("longitude"),
                        timestamp = obj.getLong("timestamp")
                    )
                )
            }
            devices
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun serializeDevices(devices: List<Device>): String {
        val array = JSONArray()
        for (device in devices) {
            val obj = JSONObject()
            obj.put("id", device.id)
            obj.put("ssid", device.ssid)
            obj.put("password", device.password)
            obj.put("city", device.city)
            obj.put("latitude", device.latitude)
            obj.put("longitude", device.longitude)
            obj.put("timestamp", device.timestamp)
            array.put(obj)
        }
        return array.toString()
    }
}
