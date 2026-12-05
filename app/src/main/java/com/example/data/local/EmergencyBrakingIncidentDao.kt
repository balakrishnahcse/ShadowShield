package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.EmergencyBrakingIncident
import kotlinx.coroutines.flow.Flow

@Dao
interface EmergencyBrakingIncidentDao {
    @Query("SELECT * FROM emergency_braking_incidents ORDER BY timestamp DESC")
    fun getAllIncidents(): Flow<List<EmergencyBrakingIncident>>

    @Query("SELECT * FROM emergency_braking_incidents WHERE incidentId = :incidentId LIMIT 1")
    suspend fun getIncidentById(incidentId: String): EmergencyBrakingIncident?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIncident(incident: EmergencyBrakingIncident): Long

    @Update
    suspend fun updateIncident(incident: EmergencyBrakingIncident)
}
