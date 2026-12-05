package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AlertHistory
import com.example.data.model.EmergencyBrakingIncident
import com.example.data.model.EmergencyContact
import com.example.data.model.JourneyRecord
import com.example.data.model.TrackingRecord

@Database(
    entities = [
        AlertHistory::class,
        EmergencyContact::class,
        TrackingRecord::class,
        JourneyRecord::class,
        EmergencyBrakingIncident::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alertHistoryDao(): AlertHistoryDao
    abstract fun emergencyContactDao(): EmergencyContactDao
    abstract fun trackingRecordDao(): TrackingRecordDao
    abstract fun journeyRecordDao(): JourneyRecordDao
    abstract fun emergencyBrakingIncidentDao(): EmergencyBrakingIncidentDao

    companion object {
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journey_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startTime` INTEGER NOT NULL,
                        `endTime` INTEGER NOT NULL,
                        `originName` TEXT NOT NULL,
                        `destinationName` TEXT NOT NULL,
                        `distanceKm` REAL NOT NULL,
                        `averageSpeedKmh` REAL NOT NULL,
                        `maxSpeedKmh` REAL NOT NULL,
                        `routeProvider` TEXT NOT NULL,
                        `status` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emergency_braking_incidents` (
                        `incidentId` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `preBrakingSpeedKmh` REAL NOT NULL,
                        `postBrakingSpeedKmh` REAL NOT NULL,
                        `speedDropKmh` REAL NOT NULL,
                        `peakDecelerationMps2` REAL NOT NULL,
                        `accelerometerPeakG` REAL NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `locationAccuracyMeters` REAL,
                        `locationTimestamp` INTEGER,
                        `isLocationStale` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `acknowledgedAt` INTEGER,
                        `sosDispatchedAt` INTEGER,
                        `dispatchSummary` TEXT NOT NULL,
                        PRIMARY KEY(`incidentId`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
