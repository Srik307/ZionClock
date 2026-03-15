package com.example.zionclock.api

import android.content.Context
import android.net.Network
import android.net.ConnectivityManager
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.FormBody
import okhttp3.ConnectionPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

class ZionClockApiService(private val context: Context? = null) {
    private val TAG = "ZionClockApiService"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false) // Disable automatic redirects
        .followSslRedirects(false)
        .connectionPool(ConnectionPool(0, 1, TimeUnit.NANOSECONDS)) // Don't reuse connections
        .build()

    suspend fun sendConfiguration(
        ssid: String,
        password: String,
        city: String,
        latitude: Double,
        longitude: Double,
        network: Network? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "========== sendConfiguration START ==========")
            Log.d(TAG, "Preparing to send configuration...")
            Log.d(TAG, "SSID: $ssid, City: $city, Lat: $latitude, Lon: $longitude")
            Log.d(TAG, "Network provided: ${if (network != null) "YES" else "NO"}")

            // If network is provided and we have context, forcefully bind to it
            var boundNetwork: Network? = null
            var previousNetwork: Network? = null

            if (network != null && context != null) {
                Log.d(TAG, "Forcefully binding process to network...")
                val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

                try {
                    // Save the previous network binding
                    previousNetwork = connectivityManager.boundNetworkForProcess
                    Log.d(TAG, "Previous network binding: $previousNetwork")

                    // Forcefully bind this process to the network
                    val bindSuccess = connectivityManager.bindProcessToNetwork(network)
                    Log.d(TAG, "Bind process to network result: $bindSuccess")

                    if (bindSuccess) {
                        boundNetwork = network
                        Log.d(TAG, "✓ Process successfully bound to provided network")
                    } else {
                        Log.w(TAG, "✗ Failed to bind process to network, continuing anyway...")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error binding process to network: ${e.message}", e)
                }
            }

            val body = FormBody.Builder()
                .add("s", ssid)
                .add("p", password)
                .add("city", city)
                .add("lat", latitude.toString())
                .add("lon", longitude.toString())
                .build()

            Log.d(TAG, "POST body: s=$ssid, p=$password, city=$city, lat=$latitude, lon=$longitude")

            val request = Request.Builder()
                .url("http://192.168.4.1/wifisave")
                .post(body)
                .addHeader("Connection", "close")
                .addHeader("Host", "192.168.4.1")
                .build()

            Log.d(TAG, "Sending POST request to http://192.168.4.1/wifisave...")
            Log.d(TAG, "Process bound to network: ${boundNetwork != null}")

            val response = client.newCall(request).execute()

            Log.d(TAG, "Response received!")
            Log.d(TAG, "Response code: ${response.code}")
            Log.d(TAG, "Response headers: ${response.headers}")

            val responseBody = response.body?.string() ?: ""
            Log.d(TAG, "Response body length: ${responseBody.length}")
            if (responseBody.isNotEmpty()) {
                Log.d(TAG, "Response body: $responseBody")
            }

            // Restore previous network binding
            if (previousNetwork != null && context != null && boundNetwork != null) {
                try {
                    Log.d(TAG, "Restoring previous network binding...")
                    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    connectivityManager.bindProcessToNetwork(previousNetwork)
                    Log.d(TAG, "✓ Previous network binding restored")
                } catch (e: Exception) {
                    Log.e(TAG, "Error restoring network binding: ${e.message}", e)
                }
            } else if (boundNetwork != null && context != null) {
                try {
                    Log.d(TAG, "Unbinding process from network...")
                    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    connectivityManager.bindProcessToNetwork(null)
                    Log.d(TAG, "✓ Process unbound from network")
                } catch (e: Exception) {
                    Log.e(TAG, "Error unbinding process: ${e.message}", e)
                }
            }

            // Accept 2xx, 3xx responses as success (device may redirect to captive portal)
            when {
                response.code in 200..299 -> {
                    Log.d(TAG, "✓ Configuration sent successfully (HTTP ${response.code})")
                    Result.success(responseBody.ifEmpty { "Configuration sent successfully" })
                }
                response.code in 300..399 -> {
                    Log.d(TAG, "✓ Configuration sent (HTTP ${response.code} - Device may be processing)")
                    Result.success("Configuration sent to device")
                }
                else -> {
                    Log.w(TAG, "✗ Unexpected response code: ${response.code}")
                    Result.failure(IOException("Response code: ${response.code}"))
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "✗ IO Error: ${e.message}", e)
            e.printStackTrace()
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "✗ Unexpected error: ${e.message}", e)
            e.printStackTrace()
            Result.failure(e)
        } finally {
            Log.d(TAG, "========== sendConfiguration END ==========")
        }
    }
}
