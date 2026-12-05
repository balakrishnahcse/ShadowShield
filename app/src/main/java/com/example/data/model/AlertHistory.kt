package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alert_history")
data class AlertHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val type: String, // e.g., "Fall Detected", "SOS Activated", "Safe Route Completed"
    val description: String,
    val location: String? = null,
    val isSynced: Boolean = false
)
