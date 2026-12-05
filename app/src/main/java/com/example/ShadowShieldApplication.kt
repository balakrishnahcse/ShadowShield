package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.google.firebase.FirebaseApp
import org.osmdroid.config.Configuration
import java.io.File

class ShadowShieldApplication : Application() {

    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()

        // Configure OSMDroid tile cache and mandatory User-Agent before any MapView is created
        try {
            val osmConfig = Configuration.getInstance()
            osmConfig.load(this, getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
            osmConfig.userAgentValue = "$packageName/1.0 (ShadowShield Personal Safety Android App)"
            val basePath = File(cacheDir, "osmdroid").apply { mkdirs() }
            val tileCache = File(basePath, "tiles").apply { mkdirs() }
            osmConfig.osmdroidBasePath = basePath
            osmConfig.osmdroidTileCache = tileCache
        } catch (e: Exception) {
            Log.e("ShadowShieldApp", "Failed to initialize OSMDroid configuration", e)
        }

        // Build Room database using non-destructive migrations to preserve existing user records
        database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "shadowshield_database"
        )
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
            .build()

        try {
            FirebaseApp.initializeApp(this)
        } catch (e: Exception) {
            Log.e("ShadowShieldApp", "Firebase initialization failed. Missing google-services.json?", e)
        }
    }
}
