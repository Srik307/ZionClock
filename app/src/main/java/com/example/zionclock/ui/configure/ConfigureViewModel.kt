package com.example.zionclock.ui.configure

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import com.example.zionclock.api.ZionClockApiService
import com.example.zionclock.data.Device
import com.example.zionclock.data.DeviceRepository
import com.example.zionclock.utils.LocationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class ConfigureViewModel(application: Application) : AndroidViewModel(application) {
    private val apiService = ZionClockApiService()
    private val repository = DeviceRepository(application)
    private val locationManager = LocationManager(application)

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
            // Send to device
            apiService.sendConfiguration(ssid, password, city, latitude, longitude)
                .onSuccess { response ->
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
                }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
