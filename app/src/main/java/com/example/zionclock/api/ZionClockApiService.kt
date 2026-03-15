package com.example.zionclock.api

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.FormBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class ZionClockApiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    suspend fun sendConfiguration(
        ssid: String,
        password: String,
        city: String,
        latitude: Double,
        longitude: Double
    ): Result<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            val body = FormBody.Builder()
                .add("s", ssid)
                .add("p", password)
                .add("city", city)
                .add("lat", latitude.toString())
                .add("lon", longitude.toString())
                .build()

            val request = Request.Builder()
                .url("http://192.168.4.1/wifisave")
                .post(body)
                .build()

            val response = client.newCall(request).execute()

            if (response.isSuccessful) {
                Result.success(response.body?.string() ?: "Success")
            } else {
                Result.failure(IOException("Response code: ${response.code}"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
