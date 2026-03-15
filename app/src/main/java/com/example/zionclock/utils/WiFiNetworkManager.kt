package com.example.zionclock.utils

import android.content.Context
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class WiFiNetworkManager(private val context: Context) {
    private val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val TAG = "WiFiNetworkManager"

    suspend fun connectToNetworkAndGetNetwork(ssid: String, password: String = ""): Network? = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "========== connectToNetworkAndGetNetwork START ==========")
            Log.d(TAG, "SSID: $ssid")
            Log.d(TAG, "Android API: ${Build.VERSION.SDK_INT}")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Log.d(TAG, "Using Android 10+ WifiNetworkSpecifier method")
                connectToNetworkAndroid10Plus(ssid, password)
            } else {
                Log.d(TAG, "Using legacy method")
                val connected = connectToNetworkLegacy(ssid, password)
                if (connected) {
                    findNetworkBySSID(ssid)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error: ${e.message}", e)
            null
        } finally {
            Log.d(TAG, "========== connectToNetworkAndGetNetwork END ==========")
        }
    }

    private suspend fun connectToNetworkAndroid10Plus(ssid: String, password: String): Network? {
        return suspendCancellableCoroutine { continuation ->
            try {
                Log.d(TAG, "Creating WifiNetworkSpecifier for $ssid...")

                val specifierBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)

                if (password.isNotEmpty()) {
                    Log.d(TAG, "Setting WPA2 passphrase")
                    specifierBuilder.setWpa2Passphrase(password)
                } else {
                    Log.d(TAG, "Open network detected")
                }

                val specifier = specifierBuilder.build()
                Log.d(TAG, "✓ WifiNetworkSpecifier created")

                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .setNetworkSpecifier(specifier)
                    .build()
                Log.d(TAG, "✓ NetworkRequest created")

                var networkCallbackReceived = false

                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        Log.d(TAG, "✓✓✓ onAvailable() callback fired! ✓✓✓")
                        Log.d(TAG, "Binding process to network...")
                        try {
                            val bindResult = connectivityManager.bindProcessToNetwork(network)
                            Log.d(TAG, "Bind result: $bindResult")
                            if (bindResult) {
                                Log.d(TAG, "✓ Process bound successfully!")
                                networkCallbackReceived = true
                                if (continuation.isActive) {
                                    continuation.resume(network)
                                }
                            } else {
                                Log.w(TAG, "Bind returned false")
                                if (continuation.isActive) {
                                    continuation.resume(null)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error binding: ${e.message}", e)
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                    }

                    override fun onUnavailable() {
                        Log.w(TAG, "✗✗✗ onUnavailable() - Network connection failed ✗✗✗")
                        if (!networkCallbackReceived && continuation.isActive) {
                            continuation.resume(null)
                        }
                    }

                    override fun onLost(network: Network) {
                        Log.w(TAG, "onLost() - Network connection lost")
                    }
                }

                Log.d(TAG, "Sending requestNetwork() request...")
                connectivityManager.requestNetwork(request, callback)
                Log.d(TAG, "✓ requestNetwork() called, waiting for callback...")

            } catch (e: Exception) {
                Log.e(TAG, "Exception in Android 10+ method: ${e.message}", e)
                e.printStackTrace()
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    private suspend fun findNetworkBySSID(ssid: String): Network? = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "Finding Network object for: $ssid")
            val current = getCurrentNetworkSSID()
            Log.d(TAG, "Current SSID: $current")

            if (current == ssid) {
                val activeNetwork = connectivityManager.activeNetwork
                if (activeNetwork != null) {
                    Log.d(TAG, "✓ Found active network")
                    return@withContext activeNetwork
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error finding network: ${e.message}", e)
            null
        }
    }

    suspend fun connectToNetwork(ssid: String, password: String = ""): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                connectToNetworkAndroid10Plus(ssid, password) != null
            } else {
                connectToNetworkLegacy(ssid, password)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error: ${e.message}", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun connectToNetworkLegacy(ssid: String, password: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val config = WifiConfiguration().apply {
                    SSID = "\"$ssid\""
                    if (password.isNotEmpty()) {
                        preSharedKey = "\"$password\""
                    } else {
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    }
                }

                val networkId = wifiManager.addNetwork(config)
                if (networkId == -1) {
                    val configs = wifiManager.configuredNetworks ?: emptyList()
                    val existing = configs.find { it.SSID == "\"$ssid\"" }
                    if (existing != null) {
                        wifiManager.enableNetwork(existing.networkId, true)
                    } else {
                        return@withContext false
                    }
                } else {
                    wifiManager.enableNetwork(networkId, true)
                }

                var connected = false
                for (attempt in 0..19) {
                    delay(500)
                    val current = wifiManager.connectionInfo?.ssid?.removeSurrounding("\"")
                    if (current == ssid) {
                        connected = true
                        break
                    }
                }
                connected
            } catch (e: Exception) {
                Log.e(TAG, "Legacy error: ${e.message}", e)
                false
            }
        }
    }

    suspend fun getCurrentNetworkSSID(): String? = withContext(Dispatchers.IO) {
        return@withContext try {
            wifiManager.connectionInfo?.ssid?.removeSurrounding("\"")
        } catch (e: Exception) {
            null
        }
    }

    suspend fun waitForNetworkConnectivity(timeoutSeconds: Int = 30): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            repeat(timeoutSeconds * 2) {
                if (connectivityManager.activeNetworkInfo?.isConnected == true) {
                    return@withContext true
                }
                delay(500)
            }
            false
        } catch (e: Exception) {
            false
        }
    }
}
