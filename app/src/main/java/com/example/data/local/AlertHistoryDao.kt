package com.example.data.local

import androidx.room.*
import com.example.data.model.AlertHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertHistoryDao {
    @Query("SELECT * FROM alert_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<AlertHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: AlertHistory)

    @Delete
    suspend fun deleteHistory(history: AlertHistory)
}
