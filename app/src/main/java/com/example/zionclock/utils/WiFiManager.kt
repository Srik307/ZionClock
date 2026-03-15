package com.example.zionclock.utils

import android.content.Context
import android.net.wifi.WifiManager
import android.Manifest
import android.annotation.SuppressLint
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.util.Log
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class WiFiManager(private val context: Context) {
    private val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val TAG = "WiFiManager"

    suspend fun scanForZionClockNetworks(): List<String> {
        return try {
            // Check for permission
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_WIFI_STATE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "ACCESS_WIFI_STATE permission not granted")
                return emptyList()
            }

            // Wait for scan to complete
            val scanResults = waitForScanResults()

            // Log all available WiFi networks before filtering
            Log.d(TAG, "=== ALL AVAILABLE WIFI NETWORKS ===")
            Log.d(TAG, "Total networks found: ${scanResults.size}")
            scanResults.forEach { scanResult ->
                Log.d(TAG, "Network SSID: '${scanResult.SSID}' | Level: ${scanResult.level} | Frequency: ${scanResult.frequency}")
            }
            Log.d(TAG, "=== END OF ALL NETWORKS ===")

            // Filter for Zion-Clock-Config networks
            val filteredResults = scanResults
                .filter { it.SSID.contains("Zion-Clock-Config", ignoreCase = true) }
                .map { it.SSID }
                .distinct()

            Log.d(TAG, "=== FILTERED NETWORKS (Zion-Clock-Config) ===")
            Log.d(TAG, "Filtered networks count: ${filteredResults.size}")
            filteredResults.forEach { ssid ->
                Log.d(TAG, "Filtered SSID: '$ssid'")
            }
            Log.d(TAG, "=== END OF FILTERED NETWORKS ===")

            filteredResults
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning for networks", e)
            e.printStackTrace()
            emptyList()
        }
    }

    @SuppressLint("NewApi")
    private suspend fun waitForScanResults(): List<ScanResult> {
        return suspendCancellableCoroutine { continuation ->
            Log.d(TAG, "waitForScanResults: WiFi Manager = $wifiManager")
            Log.d(TAG, "waitForScanResults: WiFi is enabled = ${wifiManager.isWifiEnabled}")

            val scanReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    Log.d(TAG, "BroadcastReceiver: Received action = ${intent.action}")
                    if (intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                        Log.d(TAG, "Scan results available broadcast received")
                        try {
                            context.unregisterReceiver(this)
                            Log.d(TAG, "Receiver unregistered")

                            val results = if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_WIFI_STATE
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                val scanResults = wifiManager.scanResults ?: emptyList()
                                Log.d(TAG, "Permission granted, got ${scanResults.size} results")
                                scanResults
                            } else {
                                Log.w(TAG, "ACCESS_WIFI_STATE permission not granted in receiver")
                                emptyList()
                            }
                            continuation.resume(results)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error in scan receiver", e)
                            continuation.resume(emptyList())
                        }
                    }
                }
            }

            try {
                val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
                Log.d(TAG, "Registering scan receiver with filter")
                context.registerReceiver(scanReceiver, filter, Context.RECEIVER_EXPORTED)
                Log.d(TAG, "Scan receiver registered successfully")

                Log.d(TAG, "Starting WiFi scan...")
                val success = wifiManager.startScan()
                Log.d(TAG, "WiFi scan initiated: $success")

                if (!success) {
                    Log.w(TAG, "startScan() returned false - this might be due to throttling or WiFi disabled")
                    try {
                        context.unregisterReceiver(scanReceiver)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error unregistering receiver after failed scan", e)
                    }
                    continuation.resume(emptyList())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error starting scan", e)
                e.printStackTrace()
                try {
                    context.unregisterReceiver(scanReceiver)
                } catch (ignored: Exception) {
                    Log.d(TAG, "Could not unregister receiver: ${ignored.message}")
                }
                continuation.resume(emptyList())
            }
        }
    }

    fun getAvailableNetworks(): List<String> {
        return try {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_WIFI_STATE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "ACCESS_WIFI_STATE permission not granted in getAvailableNetworks")
                emptyList()
            } else {
                val results = wifiManager.scanResults
                Log.d(TAG, "getAvailableNetworks: Found ${results.size} networks")
                val networks = results.map { it.SSID }.distinct()
                networks.forEach { ssid ->
                    Log.d(TAG, "Available Network: '$ssid'")
                }
                networks
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available networks", e)
            e.printStackTrace()
            emptyList()
        }
    }
}
