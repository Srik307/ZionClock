package com.example.zionclock.data

data class Device(
    val id: String,
    val ssid: String,
    val password: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)
