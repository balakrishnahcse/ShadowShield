package com.example.data.model

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey

@Entity(tableName = "emergency_braking_incidents")
data class EmergencyBrakingIncident(
    @PrimaryKey val incidentId: String,
    val timestamp: Long,
    val preBrakingSpeedKmh: Float,
    val postBrakingSpeedKmh: Float,
    val speedDropKmh: Float,
    val peakDecelerationMps2: Float,
    val accelerometerPeakG: Float,
    val latitude: Double?,
    val longitude: Double?,
    val locationAccuracyMeters: Float?,
    val locationTimestamp: Long?,
    val isLocationStale: Boolean,
    val status: String, // ALERT_ACTIVE, COUNTDOWN_ACTIVE, ACKNOWLEDGED_SAFE, CANCELLED_ACCIDENTAL, SMS_SUBMISSION_ATTEMPTED, SMS_COMPOSER_OPENED, NO_CONTACTS_CONFIGURED, SOS_FAILED
    val acknowledgedAt: Long? = null,
    val sosDispatchedAt: Long? = null,
    val dispatchSummary: String = ""
) {
    @get:Ignore
    val detectedAt: Long
        get() = timestamp

    @get:Ignore
    val decelerationMps2: Float
        get() = peakDecelerationMps2

    @get:Ignore
    val locationTimestampMs: Long?
        get() = locationTimestamp

    @get:Ignore
    val locationFixTimestamp: Long?
        get() = locationTimestamp
}
