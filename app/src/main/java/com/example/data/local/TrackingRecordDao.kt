package com.example.data.local

import androidx.room.*
import com.example.data.model.TrackingRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingRecordDao {
    @Query("SELECT * FROM tracking_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<TrackingRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: TrackingRecord)

    @Query("DELETE FROM tracking_records WHERE id = :id")
    suspend fun deleteRecordById(id: String)

    @Query("SELECT * FROM tracking_records WHERE timestamp < :cutoffTime AND isEmergency = 0")
    suspend fun getOldNonEmergencyRecords(cutoffTime: Long): List<TrackingRecord>

    @Query("DELETE FROM tracking_records WHERE timestamp < :cutoffTime AND isEmergency = 0")
    suspend fun deleteOldNonEmergencyRecords(cutoffTime: Long)

    @Query("UPDATE tracking_records SET isEmergency = 1 WHERE isEmergency = 0")
    suspend fun markAllAsEmergency()

    @Query("UPDATE tracking_records SET emergencyResolvedTimestamp = :resolvedTimestamp WHERE isEmergency = 1 AND emergencyResolvedTimestamp IS NULL")
    suspend fun markEmergencyResolved(resolvedTimestamp: Long)

    @Query("SELECT * FROM tracking_records WHERE isEmergency = 1 AND emergencyResolvedTimestamp IS NOT NULL AND emergencyResolvedTimestamp < :cutoffTime")
    suspend fun getOldResolvedEmergencyRecords(cutoffTime: Long): List<TrackingRecord>

    @Query("DELETE FROM tracking_records WHERE isEmergency = 1 AND emergencyResolvedTimestamp IS NOT NULL AND emergencyResolvedTimestamp < :cutoffTime")
    suspend fun deleteOldResolvedEmergencyRecords(cutoffTime: Long)
}
