package com.example.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.example.ShadowShieldApplication
import com.example.data.model.TrackingRecord
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.*
import java.util.UUID

class TrackingManager(private val context: Context) {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val appDb = (context.applicationContext as ShadowShieldApplication).database

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isEmergency = false
    private var emergencyStartTime: Long? = null

    fun setEmergencyState(active: Boolean) {
        if (active && !isEmergency) {
            isEmergency = true
            emergencyStartTime = System.currentTimeMillis()
            scope.launch {
                appDb.trackingRecordDao().markAllAsEmergency()
            }
        } else if (!active && isEmergency) {
            isEmergency = false
            val resolvedTime = System.currentTimeMillis()
            scope.launch {
                appDb.trackingRecordDao().markEmergencyResolved(resolvedTime)
            }
        }
    }

    fun uploadHeartbeat(
        latitude: Double,
        longitude: Double,
        speed: Float,
        sensorStatus: String,
        journeyStatus: String
    ) {
        scope.launch {
            try {
                val userId = auth.currentUser?.uid ?: return@launch
                val batteryLevel = getBatteryLevel()
                val timestamp = System.currentTimeMillis()
                
                val heartbeatData = mapOf(
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "timestamp" to timestamp,
                    "batteryLevel" to batteryLevel,
                    "speed" to speed,
                    "isOnline" to true,
                    "heartbeatTimestamp" to timestamp,
                    "journeyStatus" to journeyStatus,
                    "isEmergency" to isEmergency
                )
                
                firestore.collection("users").document(userId)
                    .collection("status").document("heartbeat")
                    .set(heartbeatData)
            } catch (e: Exception) {
                Log.e("TrackingManager", "Error uploading heartbeat", e)
            }
        }
    }
    
    fun saveAndUploadTrackingData(
        latitude: Double,
        longitude: Double,
        speed: Float,
        sensorStatus: String
    ) {
        scope.launch {
            try {
                val batteryLevel = getBatteryLevel()
                val timestamp = System.currentTimeMillis()
                val record = TrackingRecord(
                    id = UUID.randomUUID().toString(),
                    timestamp = timestamp,
                    latitude = latitude,
                    longitude = longitude,
                    batteryLevel = batteryLevel,
                    speed = speed,
                    sensorStatus = sensorStatus,
                    isEmergency = isEmergency,
                    emergencyResolvedTimestamp = if (!isEmergency) null else null
                )

                // 1. Save locally to Room
                appDb.trackingRecordDao().insertRecord(record)

                // 2. Upload to Firebase
                val userId = auth.currentUser?.uid
                if (userId != null) {
                    // Upload to a subcollection "tracking_data"
                    firestore.collection("users").document(userId)
                        .collection("tracking_data").document(record.id)
                        .set(record)
                        .addOnFailureListener { Log.e("TrackingManager", "Failed to upload tracking data to Firebase", it) }
                }

                // 3. Trigger Cleanup
                cleanupOldData()
            } catch (e: Exception) {
                Log.e("TrackingManager", "Error saving/uploading tracking data", e)
            }
        }
    }

    private suspend fun cleanupOldData() {
        try {
            val thirtyMinsAgo = System.currentTimeMillis() - 30 * 60 * 1000
            
            // Delete old non-emergency records
            val oldNonEmergency = appDb.trackingRecordDao().getOldNonEmergencyRecords(thirtyMinsAgo)
            appDb.trackingRecordDao().deleteOldNonEmergencyRecords(thirtyMinsAgo)

            // Configurable retention for emergency data (default 24 hours)
            val prefs = context.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
            val retentionHours = prefs.getInt("alert_pref_emergency_retention_hours", 24)
            val emergencyCutoff = System.currentTimeMillis() - retentionHours * 60 * 60 * 1000

            val oldEmergency = appDb.trackingRecordDao().getOldResolvedEmergencyRecords(emergencyCutoff)
            appDb.trackingRecordDao().deleteOldResolvedEmergencyRecords(emergencyCutoff)

            // Delete from Firebase
            val userId = auth.currentUser?.uid
            if (userId != null) {
                val batch = firestore.batch()
                var batchCount = 0

                for (record in oldNonEmergency) {
                    val docRef = firestore.collection("users").document(userId)
                        .collection("tracking_data").document(record.id)
                    batch.delete(docRef)
                    batchCount++
                }

                for (record in oldEmergency) {
                    val docRef = firestore.collection("users").document(userId)
                        .collection("tracking_data").document(record.id)
                    batch.delete(docRef)
                    batchCount++
                }

                if (batchCount > 0) {
                    // Maximum batch size in Firestore is 500, but in typical use we wouldn't exceed it per step
                    batch.commit().addOnFailureListener {
                        Log.e("TrackingManager", "Failed to delete old records from Firebase", it)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("TrackingManager", "Error in cleanupOldData", e)
        }
    }

    private fun getBatteryLevel(): Float {
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
            context.registerReceiver(null, ifilter)
        }
        val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level != -1 && scale != -1) {
            level / scale.toFloat() * 100f
        } else {
            0f
        }
    }
}
