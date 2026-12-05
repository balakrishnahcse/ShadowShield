package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlin.math.sqrt
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.telephony.SmsManager
import com.example.ShadowShieldApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import com.google.android.gms.location.FusedLocationProviderClient
import android.telephony.TelephonyManager
import android.content.BroadcastReceiver
import android.content.IntentFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class FallDetectionService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var gyroscope: Sensor? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    
    private val CHANNEL_ID = "FallDetectionServiceChannel"
    private val EMERGENCY_CHANNEL_ID = "FallDetectionEmergencyChannel"
    
    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var screenStateReceiver: BroadcastReceiver? = null
    private var shutdownReceiver: BroadcastReceiver? = null
    private var sensorHandlerThread: android.os.HandlerThread? = null
    private var sensorHandler: android.os.Handler? = null
    
    private lateinit var trackingManager: TrackingManager
    private var trackingJob: Job? = null
    private var lastKnownSpeed = 0f
    
    companion object {
        const val ACTION_START_SERVICE = "ACTION_START_SERVICE"
        const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"
        
        const val ACTION_TRIGGER_SOS = "com.example.ACTION_TRIGGER_SOS"
        const val ACTION_TRIGGER_CRASH = "com.example.ACTION_TRIGGER_CRASH"
        const val ACTION_CANCEL_ALERT = "com.example.ACTION_CANCEL_ALERT"
        const val ACTION_TOGGLE_SIREN = "com.example.ACTION_TOGGLE_SIREN"
        
        const val ACTION_FALL_DETECTED = "com.example.ACTION_FALL_DETECTED"
        const val ACTION_COUNTDOWN_STARTED = "com.example.ACTION_COUNTDOWN_STARTED"
        const val ACTION_COUNTDOWN_TICK = "com.example.ACTION_COUNTDOWN_TICK"
        const val ACTION_SOS_ACTIVATED = "com.example.ACTION_SOS_ACTIVATED"
        const val ACTION_ALERT_CANCELLED = "com.example.ACTION_ALERT_CANCELLED"
        const val ACTION_SIREN_STATE_CHANGED = "com.example.ACTION_SIREN_STATE_CHANGED"
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        
        // Use wake-up sensors if available to ensure reliable background detection when device is off/sleeping
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            
        // Setup dedicated HandlerThread to receive sensor events off the main UI thread
        sensorHandlerThread = android.os.HandlerThread("FallDetectionSensorThread").apply {
            start()
        }
        sensorHandler = android.os.Handler(sensorHandlerThread!!.looper)
        
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        registerPhoneStateReceiver()
        registerScreenStateReceiver()
        registerShutdownReceiver()
        
        // Acquire CPU WakeLock to process sensor readings when screen is off
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            wakeLock = powerManager.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "ShadowShield::FallDetectionWakeLock").apply {
                setReferenceCounted(false)
                acquire()
            }
            android.util.Log.d("FallDetectionService", "WakeLock acquired during onCreate.")
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Failed to acquire WakeLock", e)
        }
        
        trackingManager = TrackingManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                cancelAlertCountdown()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_SOS -> {
                currentAlertReason = "Fall Detected"
                startAlertCountdown()
            }
            ACTION_TRIGGER_CRASH -> {
                currentAlertReason = "Vehicle Crash / Sudden Stop"
                startAlertCountdown()
            }
            ACTION_CANCEL_ALERT -> {
                cancelAlertCountdown()
            }
            ACTION_TOGGLE_SIREN -> {
                if (isSirenPlaying) {
                    stopAlarm()
                } else {
                    playAlarm(forcePlay = true)
                }
                sendBroadcast(Intent(ACTION_SIREN_STATE_CHANGED).apply {
                    setPackage(packageName)
                    putExtra("is_playing", isSirenPlaying)
                })
            }
        }
        
        createNotificationChannel()
        showOngoingNotification()
        
        // Ensure wake lock is held
        if (wakeLock == null || wakeLock?.isHeld == false) {
            try {
                val powerManager = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                wakeLock = powerManager.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "ShadowShield::FallDetectionWakeLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
                android.util.Log.d("FallDetectionService", "WakeLock acquired during onStartCommand.")
            } catch (e: Exception) {
                android.util.Log.e("FallDetectionService", "Failed to acquire WakeLock in onStartCommand", e)
            }
        }
        
        reRegisterSensors(SensorManager.SENSOR_DELAY_GAME)
        startLiveTracking()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopLiveTracking()
        cancelAlertCountdown()
        sensorManager.unregisterListener(this)
        unregisterPhoneStateReceiver()
        unregisterScreenStateReceiver()
        unregisterShutdownReceiver()
        
        try {
            sensorHandlerThread?.quitSafely()
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error quitting sensorHandlerThread", e)
        }
        sensorHandlerThread = null
        sensorHandler = null
        
        try {
            wakeLock?.let {
                if (it.isHeld) {
                    it.release()
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error releasing WakeLock", e)
        }
        wakeLock = null
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Schedule service restart on task swiped out
        try {
            val restartIntent = Intent(applicationContext, this.javaClass).apply {
                setPackage(packageName)
            }
            val pendingIntent = PendingIntent.getService(
                applicationContext,
                1,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            alarmManager.set(
                android.app.AlarmManager.ELAPSED_REALTIME,
                android.os.SystemClock.elapsedRealtime() + 1000,
                pendingIntent
            )
            android.util.Log.d("FallDetectionService", "onTaskRemoved: Scheduled restart via AlarmManager.")
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error scheduling restart in onTaskRemoved", e)
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiver != null) return
        screenStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        android.util.Log.d("FallDetectionService", "Screen Off: Re-registering sensors at higher rate.")
                        reRegisterSensors(SensorManager.SENSOR_DELAY_GAME)
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        android.util.Log.d("FallDetectionService", "Screen On: Re-registering sensors at default game rate.")
                        reRegisterSensors(SensorManager.SENSOR_DELAY_GAME)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenStateReceiver, filter)
    }

    private fun registerShutdownReceiver() {
        if (shutdownReceiver != null) return
        shutdownReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SHUTDOWN) {
                    android.util.Log.d("FallDetectionService", "Device is shutting down. Emergency Active: $isEmergencyActive, Alert Active: $isAlertActive")
                    try {
                        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                                val status = if (isEmergencyActive || isAlertActive) "EMERGENCY_SHUTDOWN" else "INTENTIONAL_SHUTDOWN"
                                trackingManager.saveAndUploadTrackingData(
                                    latitude = location?.latitude ?: 0.0,
                                    longitude = location?.longitude ?: 0.0,
                                    speed = 0f,
                                    sensorStatus = status
                                )
                                
                                if (isEmergencyActive || isAlertActive) {
                                    val mapsLink = if (location != null) {
                                        "https://google.com/maps?q=${location.latitude},${location.longitude}"
                                    } else {
                                        "Location unavailable"
                                    }
                                    val message = "SHADOWSHIELD CRITICAL ALERT: Device shutting down during an active emergency/fall detection! Last known location: $mapsLink"
                                    for (contact in contactsList) {
                                        try {
                                            val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                                getSystemService(android.telephony.SmsManager::class.java)
                                            } else {
                                                android.telephony.SmsManager.getDefault()
                                            }
                                            smsManager.sendTextMessage(contact.phoneNumber, null, message, null, null)
                                        } catch (e: Exception) {
                                            android.util.Log.e("FallDetectionService", "Error sending shutdown SMS", e)
                                        }
                                    }
                                }
                            }
                        }
                    } catch(e: Exception) {
                        android.util.Log.e("FallDetectionService", "Could not get location during shutdown")
                    }
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SHUTDOWN)
        registerReceiver(shutdownReceiver, filter)
    }

    private fun unregisterScreenStateReceiver() {
        try {
            screenStateReceiver?.let {
                unregisterReceiver(it)
                screenStateReceiver = null
            }
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error unregistering screen state receiver", e)
        }
    }

    private fun unregisterShutdownReceiver() {
        try {
            shutdownReceiver?.let {
                unregisterReceiver(it)
                shutdownReceiver = null
            }
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error unregistering shutdown receiver", e)
        }
    }

    private fun reRegisterSensors(delay: Int) {
        try {
            sensorManager.unregisterListener(this)
            accelerometer?.also { accel ->
                sensorManager.registerListener(this, accel, delay, sensorHandler)
            }
            gyroscope?.also { gyro ->
                sensorManager.registerListener(this, gyro, delay, sensorHandler)
            }
            android.util.Log.d("FallDetectionService", "Sensors re-registered successfully with delay: $delay on background thread.")
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error re-registering sensors", e)
        }
    }

    private fun startLiveTracking() {
        if (trackingJob?.isActive == true) return
        trackingJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { location ->
                            if (location != null) {
                                val speed = if (location.hasSpeed()) location.speed else 0f
                                val sensorStatus = if (accelerometer != null && gyroscope != null) "Active" else "Degraded"
                                val journeyStatus = "ACTIVE"
                                trackingManager.saveAndUploadTrackingData(
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    speed = speed,
                                    sensorStatus = sensorStatus
                                )
                                trackingManager.uploadHeartbeat(
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    speed = speed,
                                    sensorStatus = sensorStatus,
                                    journeyStatus = journeyStatus
                                )
                            }
                        }
                } catch (e: SecurityException) {
                    android.util.Log.e("FallDetectionService", "Location permission denied for tracking", e)
                }
                delay(10000L) // Collect every 10 seconds
            }
        }
    }

    private fun stopLiveTracking() {
        trackingJob?.cancel()
        trackingJob = null
    }

    private var lastTriggerTime = 0L
    private var currentGyroMagnitude = 0.0
    private val accelHistory = java.util.Collections.synchronizedList(mutableListOf<Pair<Long, Double>>())
    private val gyroHistory = java.util.Collections.synchronizedList(mutableListOf<Pair<Long, Double>>())
    private var countDownTimer: android.os.CountDownTimer? = null
    private var isAlertActive = false
    private var sirenAudioTrack: android.media.AudioTrack? = null
    private var isSirenPlaying = false
    private var sirenThread: Thread? = null
    private var vibrator: Vibrator? = null
    private var isVibrating = false

    private var isEmergencyActive = false
    private var currentAlertReason = "Fall Detected"
    private var currentContactIndex = 0
    private var currentRetryCount = 0
    private var contactsList: List<com.example.data.model.EmergencyContact> = emptyList()
    private var telephonyReceiver: BroadcastReceiver? = null
    private var offhookStartTime = 0L
    private var retryJob: Job? = null
    private var gpsJob: Job? = null

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        
        val currentTime = System.currentTimeMillis()
        
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            val wx = event.values[0]
            val wy = event.values[1]
            val wz = event.values[2]
            currentGyroMagnitude = sqrt((wx * wx + wy * wy + wz * wz).toDouble())
            gyroHistory.add(Pair(currentTime, currentGyroMagnitude))
        } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            
            val magnitude = sqrt((x * x + y * y + z * z).toDouble()) / 9.81
            accelHistory.add(Pair(currentTime, magnitude))
            
            // Clean up old entries (keep only last 2.0 seconds)
            val windowMs = 2000L
            synchronized(accelHistory) {
                accelHistory.removeAll { currentTime - it.first > windowMs }
            }
            synchronized(gyroHistory) {
                gyroHistory.removeAll { currentTime - it.first > windowMs }
            }
            
            // Check for sudden stop/crash (magnitude > 2.5G while moving > 15 km/h)
            if (lastKnownSpeed > 4.16f && magnitude > 2.5) {
                if (currentTime - lastTriggerTime > 15000 && !isAlertActive && !isEmergencyActive) {
                    lastTriggerTime = currentTime
                    currentAlertReason = "Vehicle Crash / Sudden Stop"
                    android.util.Log.d("SHADOWSHIELD_SENSOR", "CRASH DETECTED BY MULTI-SENSOR SYSTEM!")
                    
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(applicationContext, "VEHICLE CRASH DETECTED!", Toast.LENGTH_LONG).show()
                    }
                    
                    startAlertCountdown()
                    return
                }
            }
            
            // Run fall detection algorithm
            if (currentTime - lastTriggerTime > 15000 && !isAlertActive) {
                if (detectFallFromHistory(currentTime)) {
                    lastTriggerTime = currentTime
                    currentAlertReason = "Fall Detected"
                    android.util.Log.d("SHADOWSHIELD_SENSOR", "FALL DETECTED BY MULTI-SENSOR SYSTEM!")
                    
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(applicationContext, "FALL DETECTED!", Toast.LENGTH_LONG).show()
                    }
                    
                    startAlertCountdown()
                }
            }
        }
    }

    private fun detectFallFromHistory(currentTime: Long): Boolean {
        synchronized(accelHistory) {
            synchronized(gyroHistory) {
                if (accelHistory.size < 5 || gyroHistory.size < 5) return false

                // 1. Detect Free Fall Phase (G-force drops below 0.65 G during the flight phase)
                // We look for a low-G entry within the last 1500 ms, occurring at least 30 ms ago.
                var freeFallIdx = -1
                for (i in accelHistory.indices) {
                    val entry = accelHistory[i]
                    val age = currentTime - entry.first
                    if (age in 30..1500) {
                        if (entry.second < 0.65) {
                            freeFallIdx = i
                            break
                        }
                    }
                }
                if (freeFallIdx == -1) return false

                val freeFallTime = accelHistory[freeFallIdx].first
                val freeFallVal = accelHistory[freeFallIdx].second

                // 2. Detect Impact Phase shortly after free-fall (within minTimeDelta to 800ms)
                var impactIdx = -1
                val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
                val threshold = prefs.getFloat("alert_pref_fall_sensitivity", 1.4f)
                val requiredImpact = threshold.coerceAtLeast(1.1f) 
                
                // Calculate minimum free-fall duration based on threshold to prevent short drop false positives
                // threshold 1.0 -> 20ms, threshold 3.0 -> ~300ms (filtering out drops under ~45cm)
                val minTimeDelta = ((threshold - 1.0f) * 140f).toLong().coerceIn(20L, 400L)
                
                for (i in accelHistory.indices) {
                    val entry = accelHistory[i]
                    val timeDelta = entry.first - freeFallTime
                    if (timeDelta in minTimeDelta..800L) {
                        if (entry.second > requiredImpact) {
                            impactIdx = i
                            break
                        }
                    }
                }

                if (impactIdx == -1) return false

                val impactTime = accelHistory[impactIdx].first
                val impactVal = accelHistory[impactIdx].second

                // 3. Verify Gyroscope Activity during impact (vibration/rotation upon contact)
                // Any drop contact causes gyro angular speed to spike. We require > 0.3 rad/s near the impact.
                var gyroSpikeDetected = false
                for (entry in gyroHistory) {
                    if (Math.abs(entry.first - impactTime) < 250) {
                        if (entry.second > 0.3) {
                            gyroSpikeDetected = true
                            break
                        }
                    }
                }
                if (!gyroSpikeDetected) return false

                // 4. Verify Post-Impact Stillness
                // After hitting the surface, the phone should remain relatively still.
                // This filters out manual hand-shaking where there is continuous high acceleration and rotation.
                // We check a sliding 150 ms window ending at currentTime to allow any bounces to finish.
                val stillnessDuration = currentTime - impactTime
                if (stillnessDuration < 150) {
                    return false // Wait for more stillness data to accumulate
                }

                val stillnessStart = currentTime - 150
                // Ensure we do not check stillness during the impact event itself
                if (stillnessStart < impactTime + 50) {
                    return false
                }

                var isStill = true
                var accelPointsInStillness = 0
                for (entry in accelHistory) {
                    if (entry.first in stillnessStart..currentTime) {
                        accelPointsInStillness++
                        val dev = Math.abs(entry.second - 1.0)
                        if (dev > 0.45) { // Allow slight bounce, but must settle close to 1.0 G
                            isStill = false
                            break
                        }
                    }
                }
                if (!isStill || accelPointsInStillness < 2) return false

                var gyroPointsInStillness = 0
                for (entry in gyroHistory) {
                    if (entry.first in stillnessStart..currentTime) {
                        gyroPointsInStillness++
                        if (entry.second > 1.2) { // Angular speed must be low (settled)
                            isStill = false
                            break
                        }
                    }
                }
                if (!isStill || gyroPointsInStillness < 2) return false

                android.util.Log.d("SHADOWSHIELD_SENSOR", "SUCCESS: Low height drop detected! FreeFall: $freeFallVal G, Impact: $impactVal G (Threshold: $requiredImpact G)")
                return true
            }
        }
    }

    private fun startAlertCountdown() {
        if (isAlertActive) return
        isAlertActive = true
        
        val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        val countdownSecs = prefs.getInt("alert_pref_countdown_seconds", 15)
        
        // Force the screen to turn on so the countdown and alarm are visible/operable
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "ShadowShield::CountdownWakeLock"
            )
            wl.acquire(10000) // Keep screen bright for 10 seconds
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Failed to acquire screen WakeLock in countdown", e)
        }

        startVibration()
        playAlarm()
        
        sendBroadcast(Intent(ACTION_COUNTDOWN_STARTED).apply {
            setPackage(packageName)
            putExtra("time_left", countdownSecs)
        })
        
        try {
            val mainIntent = Intent(applicationContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("trigger_sos", true)
            }
            startActivity(mainIntent)
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Could not start MainActivity from background", e)
        }

        android.os.Handler(android.os.Looper.getMainLooper()).post {
            countDownTimer?.cancel()
            countDownTimer = object : android.os.CountDownTimer((countdownSecs * 1000).toLong(), 1000) {
                override fun onTick(millisUntilFinished: Long) {
                    val secondsLeft = (millisUntilFinished / 1000).toInt()
                    updateNotificationCountdown(secondsLeft)
                    sendBroadcast(Intent(ACTION_COUNTDOWN_TICK).apply {
                        setPackage(packageName)
                        putExtra("time_left", secondsLeft)
                    })
                }

                override fun onFinish() {
                    isAlertActive = false
                    stopVibration()
                    stopAlarm()
                    updateNotificationSOSActive()
                    executeSOSAlert()
                }
            }.start()
        }
    }

    private fun cancelAlertCountdown() {
        countDownTimer?.cancel()
        countDownTimer = null
        isAlertActive = false
        
        stopVibration()
        stopAlarm()
        endEmergency()
    }

    private fun playAlarm(forcePlay: Boolean = false) {
        if (isSirenPlaying) return
        val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        val sirenEnabled = prefs.getBoolean("alert_pref_siren_enabled", true)
        if (!sirenEnabled && !forcePlay) return

        isSirenPlaying = true
        val sampleRate = 44100
        val bufferSize = android.media.AudioTrack.getMinBufferSize(
            sampleRate,
            android.media.AudioFormat.CHANNEL_OUT_MONO,
            android.media.AudioFormat.ENCODING_PCM_16BIT
        )

        try {
            val audioAttributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val audioFormat = android.media.AudioFormat.Builder()
                .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .build()

            sirenAudioTrack = android.media.AudioTrack(
                audioAttributes,
                audioFormat,
                bufferSize,
                android.media.AudioTrack.MODE_STREAM,
                android.media.AudioManager.AUDIO_SESSION_ID_GENERATE
            )

            sirenAudioTrack?.play()

            sirenThread = Thread {
                val samples = ShortArray(bufferSize)
                var angle = 0.0
                var sampleIndex = 0L

                while (isSirenPlaying) {
                    for (i in samples.indices) {
                        val currentTimeSec = sampleIndex.toDouble() / sampleRate
                        // Urgent modern electronic danger beep sequence: 
                        // Descending rapid pitch sweep (1400Hz down to 700Hz) repeating 3 times per second,
                        // with a clean 80% duty cycle for high-contrast pulsing distress signals.
                        val period = 0.33
                        val timeInPeriod = currentTimeSec % period
                        val ratio = timeInPeriod / period

                        val currentFreq = 1400.0 - (700.0 * ratio)
                        val amplitudeRatio = if (ratio < 0.8) 1.0 else 0.0
                        
                        samples[i] = (Math.sin(angle) * 16383.0 * amplitudeRatio).toInt().toShort()
                        angle += 2.0 * Math.PI * currentFreq / sampleRate
                        if (angle > 2.0 * Math.PI) {
                            angle -= 2.0 * Math.PI
                        }
                        sampleIndex++
                    }
                    sirenAudioTrack?.write(samples, 0, samples.size)
                }
            }
            sirenThread?.start()
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error playing dynamic siren", e)
        }
    }

    private fun stopAlarm() {
        isSirenPlaying = false
        try {
            sirenThread?.interrupt()
            sirenThread = null
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error stopping siren thread", e)
        }

        try {
            sirenAudioTrack?.stop()
            sirenAudioTrack?.release()
            sirenAudioTrack = null
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error releasing siren audio track", e)
        }
        sendBroadcast(Intent(ACTION_SIREN_STATE_CHANGED).apply {
            setPackage(packageName)
            putExtra("is_playing", false)
        })
    }

    private fun startVibration() {
        if (isVibrating) return
        val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        val vibrateEnabled = prefs.getBoolean("alert_pref_vibrate_enabled", true)
        if (!vibrateEnabled) return
        
        isVibrating = true
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        CoroutineScope(Dispatchers.Default).launch {
            while (isVibrating) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(500)
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    private fun stopVibration() {
        isVibrating = false
        vibrator?.cancel()
    }

    private fun executeSOSAlert() {
        isEmergencyActive = true
        trackingManager.setEmergencyState(true)
        currentContactIndex = 0
        currentRetryCount = 0
        
        sendBroadcast(Intent(ACTION_SOS_ACTIVATED).apply { setPackage(packageName) })
        updateNotificationSOSActive()

        val db = (application as ShadowShieldApplication).database
        val contactsDao = db.emergencyContactDao()
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val list = contactsDao.getAllContacts().first()
                contactsList = list.sortedBy { it.priority }
                
                if (contactsList.isNotEmpty()) {
                    logToHistory(currentAlertReason, "SOS triggered from background. Initiating contact notification.")
                    sendInitialSMSAndStartGps()
                    placeCallToCurrentContact()
                } else {
                    android.util.Log.e("FallDetectionService", "No emergency contacts found to alert!")
                    logToHistory("Alert Cancelled", "No emergency contacts available to alert.")
                    endEmergency()
                }
            } catch (e: Exception) {
                android.util.Log.e("FallDetectionService", "Error initiating SOS alert", e)
            }
        }
    }

    private fun sendInitialSMSAndStartGps() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY, null
            ).addOnSuccessListener { location ->
                val mapsLink = if (location != null) {
                    "https://google.com/maps?q=${location.latitude},${location.longitude}"
                } else {
                    "Location unavailable"
                }
                sendSMSToAllContacts(mapsLink)
                logToHistory("SMS Sent", "Initial emergency alerts sent with maps link: $mapsLink", mapsLink)
                startEmergencyGpsUpdates()
            }.addOnFailureListener {
                sendSMSToAllContacts("Location unavailable")
                logToHistory("SMS Sent", "Initial alerts sent. Location was unavailable.")
                startEmergencyGpsUpdates()
            }
        } else {
            sendSMSToAllContacts("Location unavailable")
            logToHistory("SMS Sent", "Initial alerts sent. Location permission not granted.")
            startEmergencyGpsUpdates()
        }
    }

    private fun sendSMSToAllContacts(mapsLink: String) {
        val message = "SHADOWSHIELD ALERT: ${currentAlertReason} and the user is unresponsive. Track live location: $mapsLink"
        for (contact in contactsList) {
            try {
                val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager.sendTextMessage(contact.phoneNumber, null, message, null, null)
            } catch (e: Exception) {
                android.util.Log.e("FallDetectionService", "Failed to send SMS to ${contact.phoneNumber}", e)
            }
        }
    }

    private fun registerPhoneStateReceiver() {
        if (telephonyReceiver != null) return
        
        telephonyReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
                    val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                    android.util.Log.d("FallDetectionService", "Phone State Changed: $stateStr")
                    
                    when (stateStr) {
                        TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                            offhookStartTime = System.currentTimeMillis()
                        }
                        TelephonyManager.EXTRA_STATE_IDLE -> {
                            if (isEmergencyActive && offhookStartTime > 0L) {
                                val callDuration = System.currentTimeMillis() - offhookStartTime
                                offhookStartTime = 0L
                                handleCallEnded(callDuration)
                            }
                        }
                    }
                }
            }
        }
        
        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        registerReceiver(telephonyReceiver, filter)
    }

    private fun unregisterPhoneStateReceiver() {
        try {
            telephonyReceiver?.let {
                unregisterReceiver(it)
                telephonyReceiver = null
            }
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error unregistering receiver", e)
        }
    }

    private fun handleCallEnded(duration: Long) {
        val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        val autoRetryEnabled = prefs.getBoolean("pref_auto_retry_enabled", true)
        if (!autoRetryEnabled) {
            return
        }

        // Most calls ring for up to 30 seconds before going to voicemail, 
        // and a short voicemail message takes another 15-20 seconds.
        // If the call duration is longer than 90 seconds (90000ms), we consider it fully answered and handled.
        // Otherwise, it was likely unanswered, rejected, or went to voicemail, so we should retry.
        if (duration > 90000) {
            android.util.Log.d("FallDetectionService", "Call answered successfully! Duration: ${duration / 1000}s. Ending emergency.")
            logToHistory("Call Answered", "Call answered by ${getCurrentContactName()}. Call duration: ${duration / 1000}s. Emergency ends.")
            endEmergency()
        } else {
            android.util.Log.d("FallDetectionService", "Call unanswered or rejected (or went to voicemail). Duration: ${duration / 1000}s. Preparing retry.")
            logToHistory("Call Unanswered", "Call to ${getCurrentContactName()} was not answered or went to voicemail (Duration: ${duration / 1000}s).")
            scheduleNextAttempt()
        }
    }

    private fun getCurrentContactName(): String {
        return if (currentContactIndex < contactsList.size) {
            contactsList[currentContactIndex].name
        } else {
            "Emergency Contact"
        }
    }

    private fun scheduleNextAttempt() {
        val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        val maxRetries = prefs.getInt("pref_max_retries", 3)
        val retryInterval = prefs.getInt("pref_retry_interval", 30)

        retryJob?.cancel()
        retryJob = CoroutineScope(Dispatchers.IO).launch {
            delay(retryInterval * 1000L)
            
            if (!isEmergencyActive) return@launch
            
            currentRetryCount++
            if (currentRetryCount < maxRetries) {
                android.util.Log.d("FallDetectionService", "Retrying call to ${getCurrentContactName()} (Attempt ${currentRetryCount + 1}/$maxRetries)")
                placeCallToCurrentContact()
            } else {
                currentRetryCount = 0
                currentContactIndex++
                if (currentContactIndex < contactsList.size) {
                    android.util.Log.d("FallDetectionService", "Max retries reached for previous contact. Moving to next contact: ${getCurrentContactName()}")
                    logToHistory("Contact Shift", "Max retries reached. Shifting to next contact: ${getCurrentContactName()}")
                    placeCallToCurrentContact()
                } else {
                    currentContactIndex = 0
                    android.util.Log.d("FallDetectionService", "Exhausted all contacts. Restarting loop with first contact: ${getCurrentContactName()}")
                    logToHistory("Call Cycle Reset", "All contacts tried. Restarting call cycle with first contact: ${getCurrentContactName()}")
                    placeCallToCurrentContact()
                }
            }
        }
    }

    private fun placeCallToCurrentContact() {
        if (!isEmergencyActive) return
        if (contactsList.isEmpty()) return
        
        val contact = contactsList[currentContactIndex]
        android.util.Log.d("FallDetectionService", "Placing call to ${contact.name} (${contact.phoneNumber})")
        logToHistory("Call Attempt", "Calling ${contact.name} (${contact.phoneNumber}). Attempt ${currentRetryCount + 1}")
        
        // Wake up the screen to ensure the phone app/dialer can start and dial immediately
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "ShadowShield::EmergencyCallWakeLock"
            )
            wl.acquire(10000) // Keep screen bright for 10 seconds
        } catch (e: Exception) {
            android.util.Log.e("FallDetectionService", "Error waking screen for phone call", e)
        }

        val callIntent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:${contact.phoneNumber}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.CALL_PHONE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            startActivity(callIntent)
            
            // Fallback timeout in case the phone state IDLE broadcast is never received
            // (e.g. if the user didn't grant READ_PHONE_STATE or device suppresses it).
            // We'll give the call up to 30 seconds to complete.
            val prefs = getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
            val retryInterval = prefs.getInt("pref_retry_interval", 30)
            
            retryJob?.cancel()
            retryJob = CoroutineScope(Dispatchers.IO).launch {
                delay(retryInterval * 1000L)
                if (isEmergencyActive) {
                    var isOffhook = false
                    try {
                        val tm = getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
                        if (tm.callState == android.telephony.TelephonyManager.CALL_STATE_OFFHOOK) {
                            isOffhook = true
                        }
                    } catch (e: Exception) {
                        // Ignore permission/security exceptions
                    }
                    
                    if (isOffhook) {
                        android.util.Log.d("FallDetectionService", "Fallback timer hit, but call is still active. Waiting further.")
                        // Wait another 30 seconds and check again
                        while (isOffhook && isEmergencyActive) {
                            delay(30000L)
                            try {
                                val tm = getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
                                isOffhook = (tm.callState == android.telephony.TelephonyManager.CALL_STATE_OFFHOOK)
                            } catch (e: Exception) {
                                isOffhook = false
                            }
                        }
                        if (isEmergencyActive && offhookStartTime > 0L) {
                            // Call ended after being offhook for a long time
                            val duration = System.currentTimeMillis() - offhookStartTime
                            offhookStartTime = 0L
                            handleCallEnded(duration)
                        } else if (isEmergencyActive) {
                            handleCallEnded(5000)
                        }
                    } else {
                        android.util.Log.d("FallDetectionService", "Call fallback timeout reached, forcing retry.")
                        handleCallEnded(5000) 
                    }
                }
            }
        } else {
            android.util.Log.e("FallDetectionService", "CALL_PHONE permission is missing. Cannot make the call.")
            logToHistory("Call Failed", "Cannot call ${contact.name} - CALL_PHONE permission not granted.")
        }
    }

    private fun logToHistory(type: String, description: String, location: String? = null) {
        val db = (application as ShadowShieldApplication).database
        val historyDao = db.alertHistoryDao()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val alert = com.example.data.model.AlertHistory(
                    timestamp = System.currentTimeMillis(),
                    type = type,
                    description = description,
                    location = location
                )
                historyDao.insertHistory(alert)
            } catch (e: Exception) {
                android.util.Log.e("FallDetectionService", "Failed to insert alert history", e)
            }
        }
    }

    private fun startEmergencyGpsUpdates() {
        gpsJob?.cancel()
        gpsJob = CoroutineScope(Dispatchers.IO).launch {
            while (isEmergencyActive) {
                updateGpsLocationAndLog()
                delay(30000) // update every 30 seconds
            }
        }
    }

    private fun updateGpsLocationAndLog() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY, null
            ).addOnSuccessListener { location ->
                if (location != null) {
                    val mapsLink = "https://google.com/maps?q=${location.latitude},${location.longitude}"
                    android.util.Log.d("FallDetectionService", "Live GPS update: $mapsLink")
                    logToHistory("GPS Update", "Live location tracked during emergency: $mapsLink", mapsLink)
                } else {
                    logToHistory("GPS Update", "Failed to retrieve location (GPS unavailable).")
                }
            }.addOnFailureListener {
                logToHistory("GPS Update", "Failed to retrieve location due to sensor error.")
            }
        }
    }

    private fun endEmergency() {
        isEmergencyActive = false
        trackingManager.setEmergencyState(false)
        currentContactIndex = 0
        currentRetryCount = 0
        gpsJob?.cancel()
        gpsJob = null
        retryJob?.cancel()
        retryJob = null
        showOngoingNotification()
        sendBroadcast(Intent(ACTION_ALERT_CANCELLED).apply { setPackage(packageName) })
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val serviceChannel = android.app.NotificationChannel(
                CHANNEL_ID,
                "Fall Detection Service Channel",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
            val emergencyChannel = android.app.NotificationChannel(
                EMERGENCY_CHANNEL_ID,
                "Emergency SOS Alerts",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                enableLights(true)
                lightColor = android.graphics.Color.RED
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(emergencyChannel)
        }
    }

    private fun showOngoingNotification() {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0, notificationIntent, PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ShadowShield Active")
            .setContentText("Monitoring for falls and emergencies")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .build()
            
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                startForeground(1, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(1, notification)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateNotificationCountdown(secondsLeft: Int) {
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("trigger_sos", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0, notificationIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val cancelIntent = Intent(this, FallDetectionService::class.java).apply {
            action = ACTION_CANCEL_ALERT
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val notification = NotificationCompat.Builder(this, EMERGENCY_CHANNEL_ID)
            .setContentTitle("FALL DETECTED!")
            .setContentText("Emergency alert will trigger in $secondsLeft seconds.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true) // Launches MainActivity over lockscreen
            .addAction(R.mipmap.ic_launcher, "I AM SAFE / CANCEL", cancelPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
            
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, notification)
    }

    private fun updateNotificationSOSActive() {
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0, notificationIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val cancelIntent = Intent(this, FallDetectionService::class.java).apply {
            action = ACTION_CANCEL_ALERT
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val notification = NotificationCompat.Builder(this, EMERGENCY_CHANNEL_ID)
            .setContentTitle("SOS ACTIVE!")
            .setContentText("Emergency contacts notified. GPS location sent.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .addAction(R.mipmap.ic_launcher, "DISABLE SOS", cancelPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()
            
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, notification)
    }
}
