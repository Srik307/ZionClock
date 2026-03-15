package com.example.zionclock.utils

import android.content.Context
import android.location.Location
import android.location.LocationManager as AndroidLocationManager
import android.Manifest
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class LocationManager(private val context: Context) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val androidLocationManager: AndroidLocationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as AndroidLocationManager
    private val TAG = "LocationManager"

    suspend fun getCurrentLocation(): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "========== getCurrentLocation START ==========")
            Log.d(TAG, "getCurrentLocation: Checking permissions...")

            val fineLocationGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            val coarseLocationGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            Log.d(TAG, "ACCESS_FINE_LOCATION: $fineLocationGranted")
            Log.d(TAG, "ACCESS_COARSE_LOCATION: $coarseLocationGranted")

            if (!fineLocationGranted && !coarseLocationGranted) {
                Log.w(TAG, "Location permissions not granted - EXITING")
                Log.d(TAG, "========== getCurrentLocation END (Permission Denied) ==========")
                return@withContext null
            }

            Log.d(TAG, "Permissions granted, checking if location services are enabled...")
            val isGpsEnabled = androidLocationManager.isProviderEnabled(AndroidLocationManager.GPS_PROVIDER)
            val isNetworkEnabled = androidLocationManager.isProviderEnabled(AndroidLocationManager.NETWORK_PROVIDER)
            Log.d(TAG, "GPS enabled: $isGpsEnabled, Network enabled: $isNetworkEnabled")

            if (!isGpsEnabled && !isNetworkEnabled) {
                Log.w(TAG, "Location services are not enabled")
                return@withContext null
            }

            Log.d(TAG, "Fetching location from FusedLocationProviderClient...")
            suspendCancellableCoroutine { continuation ->
                try {
                    Log.d(TAG, "Trying lastLocation first...")
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { location: Location? ->
                            Log.d(TAG, "lastLocation callback - location: $location")
                            if (location != null) {
                                Log.d(TAG, "✓ Location found: lat=${location.latitude}, lon=${location.longitude}, accuracy=${location.accuracy}m")
                                continuation.resume(Pair(location.latitude, location.longitude))
                            } else {
                                Log.w(TAG, "lastLocation is NULL, requesting fresh location updates...")
                                requestFreshLocation(continuation)
                            }
                        }
                        .addOnFailureListener { exception ->
                            Log.e(TAG, "✗ lastLocation failed: ${exception.message}", exception)
                            Log.w(TAG, "Attempting to request fresh location...")
                            requestFreshLocation(continuation)
                        }
                } catch (e: SecurityException) {
                    Log.e(TAG, "✗ SecurityException in getCurrentLocation: ${e.message}", e)
                    continuation.resume(null)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "✗ Unexpected error in getCurrentLocation: ${e.message}", e)
            e.printStackTrace()
            Log.d(TAG, "========== getCurrentLocation END (Exception) ==========")
            null
        }
    }

    private fun requestFreshLocation(continuation: CancellableContinuation<Pair<Double, Double>?>) {
        try {
            Log.d(TAG, "Requesting location updates...")

            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                .setMaxUpdateDelayMillis(2000)
                .build()

            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                var locationReceived = false
                var timeoutHandler: android.os.Handler? = null
                var locationCallback: LocationCallback? = null

                locationCallback = object : LocationCallback() {
                    override fun onLocationResult(locationResult: LocationResult) {
                        Log.d(TAG, "Location update received")
                        if (!locationReceived && locationResult.locations.isNotEmpty()) {
                            val location = locationResult.locations[0]
                            locationReceived = true
                            Log.d(TAG, "✓ Fresh location received: lat=${location.latitude}, lon=${location.longitude}")

                            // Remove timeout
                            timeoutHandler?.removeCallbacksAndMessages(null)

                            // Stop requesting updates
                            try {
                                fusedLocationClient.removeLocationUpdates(this)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error removing location updates", e)
                            }

                            if (continuation.isActive) {
                                continuation.resume(Pair(location.latitude, location.longitude))
                            }
                        }
                    }
                }

                try {
                    fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null)
                    Log.d(TAG, "Location update request sent, waiting for response (timeout: 10 seconds)...")

                    // Set timeout for 10 seconds
                    timeoutHandler = android.os.Handler(android.os.Looper.getMainLooper())
                    timeoutHandler.postDelayed({
                        if (!locationReceived) {
                            Log.w(TAG, "✗ Location timeout - no update received within 10 seconds")
                            try {
                                if (locationCallback != null) {
                                    fusedLocationClient.removeLocationUpdates(locationCallback)
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Error removing location updates on timeout", e)
                            }
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                    }, 10000)
                } catch (e: SecurityException) {
                    Log.e(TAG, "✗ SecurityException in requestFreshLocation: ${e.message}", e)
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            } else {
                Log.e(TAG, "✗ Permission check failed in requestFreshLocation")
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "✗ Error requesting fresh location: ${e.message}", e)
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }
}
