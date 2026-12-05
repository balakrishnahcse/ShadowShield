package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.JourneyRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface JourneyRecordDao {
    @Query("SELECT * FROM journey_records ORDER BY endTime DESC")
    fun getAllJourneys(): Flow<List<JourneyRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJourney(record: JourneyRecord): Long
}
