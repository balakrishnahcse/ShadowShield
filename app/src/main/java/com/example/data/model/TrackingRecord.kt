package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracking_records")
data class TrackingRecord(
    @PrimaryKey val id: String, // typically UUID
    val timestamp: Long,
    val latitude: Double,
    val longitude: Double,
    val batteryLevel: Float,
    val speed: Float, // m/s
    val sensorStatus: String,
    val isEmergency: Boolean = false,
    val emergencyResolvedTimestamp: Long? = null
) {
    // No-arg constructor for Firebase
    constructor() : this("", 0L, 0.0, 0.0, 0f, 0f, "", false, null)
}
