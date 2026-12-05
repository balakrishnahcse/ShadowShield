package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "journey_records")
data class JourneyRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val startTime: Long,
    val endTime: Long,
    val originName: String,
    val destinationName: String,
    val distanceKm: Double,
    val averageSpeedKmh: Float,
    val maxSpeedKmh: Float,
    val routeProvider: String,
    val status: String // e.g., "COMPLETED", "ENDED_MANUALLY"
)
