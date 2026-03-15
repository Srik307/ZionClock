package com.example.zionclock.ui.configure

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.example.zionclock.api.ZionClockApiService
import com.example.zionclock.data.Device
import com.example.zionclock.data.DeviceRepository
import com.example.zionclock.utils.LocationManager
import com.example.zionclock.utils.WiFiNetworkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class ConfigureViewModel(private val application: Application) : AndroidViewModel(application) {
    private val apiService = ZionClockApiService(application) // Pass application context
    private val repository = DeviceRepository(application)
    private val locationManager = LocationManager(application)
    private val wifiNetworkManager = WiFiNetworkManager(application)
    private val TAG = "ConfigureViewModel"

    suspend fun fetchLocation(context: Context): Pair<Double, Double>? {
        return withContext(Dispatchers.IO) {
            locationManager.getCurrentLocation()
        }
    }

    suspend fun sendConfiguration(
        ssid: String,
        password: String,
        city: String,
        latitude: Double,
        longitude: Double
    ): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "========== sendConfiguration START ==========")
            Log.d(TAG, "sendConfiguration called with SSID: $ssid")

            // Save the current network SSID
            val currentNetworkSSID = wifiNetworkManager.getCurrentNetworkSSID()
            Log.d(TAG, "Current network: $currentNetworkSSID")

            // Connect to Zion-Clock-Config and get the Network object
            Log.d(TAG, "Attempting to connect to Zion-Clock-Config network and get Network object...")
            val zionNetwork = wifiNetworkManager.connectToNetworkAndGetNetwork("Zion-Clock-Config")

            if (zionNetwork == null) {
                Log.w(TAG, "Could not get Zion-Clock-Config network object")
                Log.w(TAG, "Attempting direct send anyway (may fail if on different network)")
            } else {
                Log.d(TAG, "✓ Successfully got Zion-Clock-Config Network object")
                Log.d(TAG, "Waiting for network stability...")
                val hasConnectivity = wifiNetworkManager.waitForNetworkConnectivity(15)
                Log.d(TAG, "Network connectivity result: $hasConnectivity")
            }

            // Small delay to ensure network is ready
            Log.d(TAG, "Waiting 2 seconds for network to stabilize...")
            kotlinx.coroutines.delay(2000)

            // Send to device with network binding
            Log.d(TAG, "Sending configuration to device at 192.168.4.1...")
            Log.d(TAG, "Using network binding: ${if (zionNetwork != null) "YES" else "NO"}")
            val result = apiService.sendConfiguration(ssid, password, city, latitude, longitude, zionNetwork)

            Log.d(TAG, "API call result: ${result.getOrNull() ?: result.exceptionOrNull()?.message}")

            // Try to switch back to original network
            if (currentNetworkSSID != null && currentNetworkSSID != "Zion-Clock-Config") {
                Log.d(TAG, "Switching back to original network: $currentNetworkSSID")
                val switchedBack = wifiNetworkManager.connectToNetwork(currentNetworkSSID)
                Log.d(TAG, "Switch back result: $switchedBack")
            }

            result.onSuccess { response ->
                Log.d(TAG, "✓ Configuration sent successfully")
                Log.d(TAG, "Response: $response")
                // Save locally
                val device = Device(
                    id = UUID.randomUUID().toString(),
                    ssid = ssid,
                    password = password,
                    city = city,
                    latitude = latitude,
                    longitude = longitude
                )
                repository.addDevice(device)
                Log.d(TAG, "Device saved to local repository")
            }.onFailure { error ->
                Log.e(TAG, "✗ Configuration send failed: ${error.message}", error)
            }

            Log.d(TAG, "========== sendConfiguration END ==========")
            result
        } catch (e: Exception) {
            Log.e(TAG, "✗ Error sending configuration: ${e.message}", e)
            e.printStackTrace()
            Log.d(TAG, "========== sendConfiguration END (Exception) ==========")
            Result.failure(e)
        }
    }
}
