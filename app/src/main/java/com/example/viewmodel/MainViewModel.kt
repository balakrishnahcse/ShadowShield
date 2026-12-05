package com.example.viewmodel

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.location.Location
import android.view.Surface
import android.view.WindowManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.CountDownTimer
import android.os.Looper
import android.telephony.SmsManager
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.util.Log
import androidx.core.app.NotificationCompat

import kotlin.math.*
import org.osmdroid.util.GeoPoint
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.ShadowShieldApplication
import com.example.data.model.AlertHistory
import com.example.data.model.EmergencyBrakingIncident
import com.example.data.model.EmergencyContact
import com.example.data.model.JourneyRecord
import com.example.service.FallDetectionService
import com.example.utils.EmergencyBrakingDetector
import com.example.utils.EmergencyBrakingEvent
import com.example.utils.ManeuverAnnouncementStage
import com.example.utils.NavigationManeuverStep
import com.example.utils.TurnByTurnVoiceNavigator
import com.google.android.gms.location.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class StationarySafetyState {
    DISABLED,
    MONITORING,
    CANDIDATE,
    ALERT_ACTIVE,
    ACKNOWLEDGED,
    SOS_PENDING,
    SOS_DISPATCHED,
    CANCELLED
}

data class RoutingEndpointCandidate(
    val providerName: String,
    val profileUsed: String,
    val travelMode: String,
    val url: String
)

data class RouteValidationResult(
    val isGeometryAndDistanceValid: Boolean,
    val isEtaValid: Boolean,
    val roadDistanceKm: Double,
    val durationSeconds: Double?,
    val impliedSpeedKmh: Double?,
    val formattedDistance: String,
    val formattedEta: String,
    val providerName: String,
    val profileUsed: String,
    val calculationStatus: String,
    val errorMessage: String?
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    val voiceNavigator = TurnByTurnVoiceNavigator()
    internal var voiceSpeechInterceptor: ((String) -> Unit)? = null

    private val _isVoiceGuidanceEnabled = MutableStateFlow(true)
    val isVoiceGuidanceEnabled: StateFlow<Boolean> = _isVoiceGuidanceEnabled

    private val _isVoiceMuted = MutableStateFlow(false)
    val isVoiceMuted: StateFlow<Boolean> = _isVoiceMuted

    private val _voiceGuidanceStatusText = MutableStateFlow("Voice guidance ready")
    val voiceGuidanceStatusText: StateFlow<String> = _voiceGuidanceStatusText

    private val _hasManeuverSteps = MutableStateFlow(false)
    val hasManeuverSteps: StateFlow<Boolean> = _hasManeuverSteps

    private val _activeManeuverStepIndex = MutableStateFlow(0)
    val activeManeuverStepIndex: StateFlow<Int> = _activeManeuverStepIndex

    private val _spokenVoiceInstructions = MutableStateFlow<List<String>>(emptyList())
    val spokenVoiceInstructions: StateFlow<List<String>> = _spokenVoiceInstructions

    private val _lastSpokenVoiceInstruction = MutableStateFlow<String?>(null)
    val lastSpokenVoiceInstruction: StateFlow<String?> = _lastSpokenVoiceInstruction

    init {
        try {
            tts = TextToSpeech(application) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    tts?.language = Locale.US
                    try {
                        val navAudioAttrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                        tts?.setAudioAttributes(navAudioAttrs)
                    } catch (_: Exception) {}
                }
            }
        } catch (e: Exception) {
            Log.w("MainViewModel", "TextToSpeech initialization skipped in current environment", e)
        }
    }

    internal fun speakManeuver(text: String, flushQueue: Boolean = true): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        if (!_isVoiceGuidanceEnabled.value || _isVoiceMuted.value) {
            _voiceGuidanceStatusText.value = if (!_isVoiceGuidanceEnabled.value) {
                "Voice guidance OFF"
            } else {
                "Voice guidance Muted"
            }
            return false
        }
        _lastSpokenVoiceInstruction.value = clean
        _spokenVoiceInstructions.value = _spokenVoiceInstructions.value + clean
        voiceSpeechInterceptor?.invoke(clean)
        try {
            val queueMode = if (flushQueue) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = "shadowshield_nav_${_spokenVoiceInstructions.value.size}"
            tts?.speak(clean, queueMode, null, utteranceId)
        } catch (e: Exception) {
            Log.w("MainViewModel", "TTS speak invocation error", e)
        }
        return true
    }

    fun setVoiceGuidanceEnabled(enabled: Boolean) {
        _isVoiceGuidanceEnabled.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pref_voice_guidance_enabled", enabled).apply()
        if (!enabled) {
            try {
                tts?.stop()
            } catch (_: Exception) {}
            _voiceGuidanceStatusText.value = "Voice guidance OFF"
        } else {
            _voiceGuidanceStatusText.value = if (_isVoiceMuted.value) {
                "Voice guidance Muted"
            } else if (_isJourneyActive.value) {
                "Voice guidance active"
            } else {
                "Voice guidance ready"
            }
        }
    }

    fun setVoiceMuted(muted: Boolean) {
        _isVoiceMuted.value = muted
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pref_voice_guidance_muted", muted).apply()
        if (muted) {
            try {
                tts?.stop()
            } catch (_: Exception) {}
            _voiceGuidanceStatusText.value = "Voice guidance Muted"
        } else {
            if (!_isVoiceGuidanceEnabled.value) {
                _isVoiceGuidanceEnabled.value = true
                prefs.edit().putBoolean("pref_voice_guidance_enabled", true).apply()
            }
            _voiceGuidanceStatusText.value = if (_isJourneyActive.value) {
                "Voice guidance active"
            } else {
                "Voice guidance ready"
            }
        }
    }

    fun toggleVoiceGuidanceMute() {
        if (!_isVoiceGuidanceEnabled.value) {
            setVoiceGuidanceEnabled(true)
            setVoiceMuted(false)
        } else {
            setVoiceMuted(!_isVoiceMuted.value)
        }
    }

    internal fun clearSpokenVoiceInstructionsForTest() {
        _spokenVoiceInstructions.value = emptyList()
        _lastSpokenVoiceInstruction.value = null
    }

    private val db = (application as ShadowShieldApplication).database
    private val historyDao = db.alertHistoryDao()
    private val contactsDao = db.emergencyContactDao()
    private val journeyDao = db.journeyRecordDao()
    private val brakingIncidentDao = db.emergencyBrakingIncidentDao()

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val fusedLocationClient: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(application)
    private var locationCallback: LocationCallback? = null

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private val _currentSpeed = MutableStateFlow(0f)
    val currentSpeed: StateFlow<Float> = _currentSpeed

    private val _averageSpeed = MutableStateFlow(0f)
    val averageSpeed: StateFlow<Float> = _averageSpeed

    private val _maxSpeed = MutableStateFlow(0f)
    val maxSpeed: StateFlow<Float> = _maxSpeed

    private val _locationAccuracy = MutableStateFlow<Float?>(null)
    val locationAccuracy: StateFlow<Float?> = _locationAccuracy

    private val _goodGpsAccuracyThresholdMeters = MutableStateFlow(DEFAULT_GOOD_GPS_ACCURACY_METERS)
    val goodGpsAccuracyThresholdMeters: StateFlow<Float> = _goodGpsAccuracyThresholdMeters

    private val _moderateGpsAccuracyThresholdMeters = MutableStateFlow(DEFAULT_MODERATE_GPS_ACCURACY_METERS)
    val moderateGpsAccuracyThresholdMeters: StateFlow<Float> = _moderateGpsAccuracyThresholdMeters

    private val _gpsAccuracyStatusLabel = MutableStateFlow("Waiting for GPS")
    val gpsAccuracyStatusLabel: StateFlow<String> = _gpsAccuracyStatusLabel

    private val _isGpsSignalWeakWarning = MutableStateFlow(false)
    val isGpsSignalWeakWarning: StateFlow<Boolean> = _isGpsSignalWeakWarning

    private val _hasPreciseLocationPermission = MutableStateFlow(true)
    val hasPreciseLocationPermission: StateFlow<Boolean> = _hasPreciseLocationPermission

    private val _lastReliableLocation = MutableStateFlow<Location?>(null)
    val lastReliableLocation: StateFlow<Location?> = _lastReliableLocation

    private val _rejectedImpossibleJumpCount = MutableStateFlow(0)
    val rejectedImpossibleJumpCount: StateFlow<Int> = _rejectedImpossibleJumpCount

    private val _activeLocationIntervalMs = MutableStateFlow(IDLE_LOCATION_INTERVAL_MS)
    val activeLocationIntervalMs: StateFlow<Long> = _activeLocationIntervalMs

    private val _googleMapTypeMode = MutableStateFlow("SATELLITE")
    val googleMapTypeMode: StateFlow<String> = _googleMapTypeMode

    private val _distanceToNextManeuverMeters = MutableStateFlow<Double?>(null)
    val distanceToNextManeuverMeters: StateFlow<Double?> = _distanceToNextManeuverMeters

    private val _isSpeedReliable = MutableStateFlow(false)
    val isSpeedReliable: StateFlow<Boolean> = _isSpeedReliable

    private val _gpsStatusText = MutableStateFlow("Waiting for GPS")
    val gpsStatusText: StateFlow<String> = _gpsStatusText

    private val _isLocationServicesEnabled = MutableStateFlow(true)
    val isLocationServicesEnabled: StateFlow<Boolean> = _isLocationServicesEnabled

    private val _overspeedThresholdKmh = MutableStateFlow(80f)
    val overspeedThresholdKmh: StateFlow<Float> = _overspeedThresholdKmh

    private val _isOverspeedWarning = MutableStateFlow(false)
    val isOverspeedWarning: StateFlow<Boolean> = _isOverspeedWarning

    private val _routingProviderStatus = MutableStateFlow("Standby")
    val routingProviderStatus: StateFlow<String> = _routingProviderStatus

    private val _routingProviderName = MutableStateFlow("Standby")
    val routingProviderName: StateFlow<String> = _routingProviderName

    private val _routingProfileUsed = MutableStateFlow("Standby")
    val routingProfileUsed: StateFlow<String> = _routingProfileUsed

    private val _routeCalculationStatus = MutableStateFlow("Standby")
    val routeCalculationStatus: StateFlow<String> = _routeCalculationStatus

    private val _isRouteEtaValid = MutableStateFlow(false)
    val isRouteEtaValid: StateFlow<Boolean> = _isRouteEtaValid

    private val _lastValidatedImpliedSpeedKmh = MutableStateFlow<Double?>(null)
    val lastValidatedImpliedSpeedKmh: StateFlow<Double?> = _lastValidatedImpliedSpeedKmh

    private val _lastRequestedRouteUrl = MutableStateFlow("")
    val lastRequestedRouteUrl: StateFlow<String> = _lastRequestedRouteUrl

    private val _isRouteLoading = MutableStateFlow(false)
    val isRouteLoading: StateFlow<Boolean> = _isRouteLoading

    private val _isSirenActive = MutableStateFlow(false)
    val isSirenActive: StateFlow<Boolean> = _isSirenActive

    private val _directDistanceKm = MutableStateFlow(0.0)
    val directDistanceKm: StateFlow<Double> = _directDistanceKm

    private val _isLocationOnlyMode = MutableStateFlow(false)
    val isLocationOnlyMode: StateFlow<Boolean> = _isLocationOnlyMode

    // Live GPS Navigation Pointer, Bearing & Smooth Interpolation State
    private val _navigationBearingDegrees = MutableStateFlow<Float?>(null)
    val navigationBearingDegrees: StateFlow<Float?> = _navigationBearingDegrees

    private val _previousNavigationBearingDegrees = MutableStateFlow<Float?>(null)
    val previousNavigationBearingDegrees: StateFlow<Float?> = _previousNavigationBearingDegrees

    private val _previousNavigationGeoPoint = MutableStateFlow<GeoPoint?>(null)
    val previousNavigationGeoPoint: StateFlow<GeoPoint?> = _previousNavigationGeoPoint

    private val _isBearingAvailable = MutableStateFlow(false)
    val isBearingAvailable: StateFlow<Boolean> = _isBearingAvailable

    private val _bearingStatusText = MutableStateFlow("Bearing unavailable (awaiting movement)")
    val bearingStatusText: StateFlow<String> = _bearingStatusText

    // Separate Device Orientation Heading vs. GPS Travel Course State
    private val _deviceOrientationHeadingDegrees = MutableStateFlow<Float?>(null)
    val deviceOrientationHeadingDegrees: StateFlow<Float?> = _deviceOrientationHeadingDegrees

    private val _gpsTravelCourseDegrees = MutableStateFlow<Float?>(null)
    val gpsTravelCourseDegrees: StateFlow<Float?> = _gpsTravelCourseDegrees

    private val _isOrientationSensorRegistered = MutableStateFlow(false)
    val isOrientationSensorRegistered: StateFlow<Boolean> = _isOrientationSensorRegistered

    private val _activeOrientationSensorType = MutableStateFlow<Int?>(null)
    val activeOrientationSensorType: StateFlow<Int?> = _activeOrientationSensorType

    private var latestSensorHeadingDegrees: Float? = null
    private var lastSensorHeadingTimestampMs: Long = 0L
    private var isLatestSensorHeadingReliable: Boolean = false
    private var lastGpsCourseBearingDegrees: Float? = null
    private var lastGpsCourseTimestampMs: Long = 0L
    private var lastValidNavigationBearingDegrees: Float? = null
    internal var displayRotationOverrideForTest: Int? = null

    private val rotationMatrixBuffer = FloatArray(9)
    private val fallbackGravityValues = FloatArray(3)
    private val fallbackGeomagneticValues = FloatArray(3)
    private var hasFallbackGravity = false
    private var hasFallbackGeomagnetic = false

    private val orientationSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            val nowMs = System.currentTimeMillis()
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                        onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
                        return
                    }
                    processRotationVectorSample(
                        rotationVector = event.values,
                        accuracy = event.accuracy,
                        applyMagneticDeclination = true,
                        nowMs = nowMs
                    )
                }
                Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                    if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                        onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
                        return
                    }
                    processRotationVectorSample(
                        rotationVector = event.values,
                        accuracy = event.accuracy,
                        applyMagneticDeclination = false,
                        nowMs = nowMs
                    )
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    if (event.values.size >= 3) {
                        fallbackGravityValues[0] = event.values[0]
                        fallbackGravityValues[1] = event.values[1]
                        fallbackGravityValues[2] = event.values[2]
                        hasFallbackGravity = true
                        if (hasFallbackGeomagnetic) {
                            if (SensorManager.getRotationMatrix(
                                    rotationMatrixBuffer,
                                    null,
                                    fallbackGravityValues,
                                    fallbackGeomagneticValues
                                )
                            ) {
                                processOrientationRotationMatrix(
                                    rotationMatrix = rotationMatrixBuffer,
                                    accuracy = event.accuracy,
                                    applyMagneticDeclination = true,
                                    nowMs = nowMs
                                )
                            }
                        }
                    }
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                        onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
                        return
                    }
                    if (event.values.size >= 3) {
                        fallbackGeomagneticValues[0] = event.values[0]
                        fallbackGeomagneticValues[1] = event.values[1]
                        fallbackGeomagneticValues[2] = event.values[2]
                        hasFallbackGeomagnetic = true
                        if (hasFallbackGravity) {
                            if (SensorManager.getRotationMatrix(
                                    rotationMatrixBuffer,
                                    null,
                                    fallbackGravityValues,
                                    fallbackGeomagneticValues
                                )
                            ) {
                                processOrientationRotationMatrix(
                                    rotationMatrix = rotationMatrixBuffer,
                                    accuracy = event.accuracy,
                                    applyMagneticDeclination = true,
                                    nowMs = nowMs
                                )
                            }
                        }
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                onDeviceOrientationSensorHeading(
                    rawHeadingDegrees = Float.NaN,
                    accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE,
                    nowMs = System.currentTimeMillis()
                )
            }
        }
    }

    // Map Follow Mode & Camera Recenter State
    private val _isMapFollowModeEnabled = MutableStateFlow(true)
    val isMapFollowModeEnabled: StateFlow<Boolean> = _isMapFollowModeEnabled

    private val _cameraCenterTarget = MutableStateFlow<GeoPoint?>(null)
    val cameraCenterTarget: StateFlow<GeoPoint?> = _cameraCenterTarget

    // Route Progress & Deviation Telemetry State
    private val _remainingRoadDistanceKm = MutableStateFlow<Double?>(null)
    val remainingRoadDistanceKm: StateFlow<Double?> = _remainingRoadDistanceKm

    private val _routeDeviationDistanceMeters = MutableStateFlow(0.0)
    val routeDeviationDistanceMeters: StateFlow<Double> = _routeDeviationDistanceMeters

    private val _routeDeviationStatusText = MutableStateFlow("Standby (Not navigating)")
    val routeDeviationStatusText: StateFlow<String> = _routeDeviationStatusText

    private val _navigationTrackingStatusText = MutableStateFlow("Standby")
    val navigationTrackingStatusText: StateFlow<String> = _navigationTrackingStatusText

    private val _lastDeviationDecisionLog = MutableStateFlow("")
    val lastDeviationDecisionLog: StateFlow<String> = _lastDeviationDecisionLog

    // Stationary Safety Check State Machine (Explicitly Disabled by Default)
    private val _stationarySafetyCheckEnabled = MutableStateFlow(false)
    val stationarySafetyCheckEnabled: StateFlow<Boolean> = _stationarySafetyCheckEnabled

    private val _stationarySafetyState = MutableStateFlow(StationarySafetyState.DISABLED)
    val stationarySafetyState: StateFlow<StationarySafetyState> = _stationarySafetyState

    private val _stationaryThresholdSeconds = MutableStateFlow(DEFAULT_STATIONARY_THRESHOLD_SECONDS)
    val stationaryThresholdSeconds: StateFlow<Int> = _stationaryThresholdSeconds

    private val _stationaryCountdownSeconds = MutableStateFlow(DEFAULT_STATIONARY_COUNTDOWN_SECONDS)
    val stationaryCountdownSeconds: StateFlow<Int> = _stationaryCountdownSeconds

    private val _stationaryAlertRemainingSeconds = MutableStateFlow(DEFAULT_STATIONARY_COUNTDOWN_SECONDS)
    val stationaryAlertRemainingSeconds: StateFlow<Int> = _stationaryAlertRemainingSeconds

    private val _stationaryIncidentId = MutableStateFlow<String?>(null)
    val stationaryIncidentId: StateFlow<String?> = _stationaryIncidentId

    private var stationaryCountdownJob: kotlinx.coroutines.Job? = null
    private var stationaryAnchorLocation: Location? = null
    private var stationaryCandidateStartTimeMs = 0L
    private var stationaryCandidateSamples = 0
    private var lastStationaryEvaluatedTimeMs = -1L
    private var consecutiveMovingSamplesAfterStationary = 0
    private var stationaryAlertCount = 0
    private var stationarySosDispatchCount = 0
    private val dispatchedStationarySosIncidentIds = mutableSetOf<String>()
    private val acknowledgedStationaryIncidentIds = mutableSetOf<String>()
    private val cancelledStationaryIncidentIds = mutableSetOf<String>()
    private var latestStationaryAccelMagnitudeG: Float = 1.0f
    private var lastStationaryAccelTimestampMs: Long = 0L

    // Emergency Braking Safety Alert State & Detector
    val emergencyBrakingDetector = EmergencyBrakingDetector()

    private val _emergencyBrakingEnabled = MutableStateFlow(false)
    val emergencyBrakingEnabled: StateFlow<Boolean> = _emergencyBrakingEnabled

    private val _emergencyBrakingCountdownSeconds = MutableStateFlow(20)
    val emergencyBrakingCountdownSeconds: StateFlow<Int> = _emergencyBrakingCountdownSeconds

    private val _emergencyBrakingDecelThresholdMps2 = MutableStateFlow(EmergencyBrakingDetector.DEFAULT_MIN_DECEL_MPS2)
    val emergencyBrakingDecelThresholdMps2: StateFlow<Float> = _emergencyBrakingDecelThresholdMps2

    private val _emergencyBrakingSpeedDropKmh = MutableStateFlow(EmergencyBrakingDetector.DEFAULT_MIN_SPEED_DROP_KMH)
    val emergencyBrakingSpeedDropKmh: StateFlow<Float> = _emergencyBrakingSpeedDropKmh

    private val _activeBrakingIncident = MutableStateFlow<EmergencyBrakingIncident?>(null)
    val activeBrakingIncident: StateFlow<EmergencyBrakingIncident?> = _activeBrakingIncident

    private val _brakingAlertRemainingSeconds = MutableStateFlow(20)
    val brakingAlertRemainingSeconds: StateFlow<Int> = _brakingAlertRemainingSeconds

    private val _lastSosDispatchStatus = MutableStateFlow<String?>(null)
    val lastSosDispatchStatus: StateFlow<String?> = _lastSosDispatchStatus

    private var brakingCountdownJob: kotlinx.coroutines.Job? = null
    private val dispatchedBrakingSosIds = mutableSetOf<String>()
    private val acknowledgedBrakingIncidentIds = mutableSetOf<String>()
    private val cancelledBrakingIncidentIds = mutableSetOf<String>()
    private var sensorManager: SensorManager? = null
    private var hasAutoInitializedOrigin = false

    private val brakingAccelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            val ax = event.values.getOrNull(0) ?: return
            val ay = event.values.getOrNull(1) ?: return
            val az = event.values.getOrNull(2) ?: return
            val magMps2 = sqrt(ax * ax + ay * ay + az * az)
            val magG = if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
                // Convert linear acceleration m/s^2 into equivalent G above 1.0G baseline
                1.0f + (magMps2 / 9.80665f)
            } else {
                magMps2 / 9.80665f
            }
            val nowMs = System.currentTimeMillis()
            if (_emergencyBrakingEnabled.value) {
                emergencyBrakingDetector.recordAccelerometerMagnitudeG(magG, nowMs)
            }
            if (_stationarySafetyCheckEnabled.value) {
                latestStationaryAccelMagnitudeG = magG
                lastStationaryAccelTimestampMs = nowMs
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private var previousValidLocation: Location? = null
    private var smoothedSpeedKmh = 0f
    private var speedSamplesSum = 0.0
    private var speedSamplesCount = 0
    private var staleSpeedCheckJob: kotlinx.coroutines.Job? = null
    private var lastOverspeedAlertTime = 0L

    private val _isSearchingOrigin = MutableStateFlow(false)
    val isSearchingOrigin: StateFlow<Boolean> = _isSearchingOrigin

    private val _isSearchingDest = MutableStateFlow(false)
    val isSearchingDest: StateFlow<Boolean> = _isSearchingDest

    private var searchOriginJob: kotlinx.coroutines.Job? = null
    private var searchDestJob: kotlinx.coroutines.Job? = null
    private var routeCalcJob: kotlinx.coroutines.Job? = null

    val contacts: StateFlow<List<EmergencyContact>> = contactsDao.getAllContacts()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val history: StateFlow<List<AlertHistory>> = historyDao.getAllHistory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val journeys: StateFlow<List<JourneyRecord>> = journeyDao.getAllJourneys()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val brakingIncidents: StateFlow<List<EmergencyBrakingIncident>> = brakingIncidentDao.getAllIncidents()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _isSosActive = MutableStateFlow(false)
    val isSosActive: StateFlow<Boolean> = _isSosActive
    
    private val _showCountdown = MutableStateFlow(false)
    val showCountdown: StateFlow<Boolean> = _showCountdown
    
    private val _countdownTime = MutableStateFlow(15)
    val countdownTime: StateFlow<Int> = _countdownTime

    // Safe Walk Monitored Journey State
    private val _isJourneyActive = MutableStateFlow(false)
    private var lastLocationTime = 0L
    private var lastLocationPoint: Location? = null
    
    val isRouteDeviationWarning = MutableStateFlow(false)
    val isInactiveWarning = MutableStateFlow(false)
    
    // Safety Thresholds, Route Speed Validation & Off-Route Deviation Incident State
    companion object {
        const val DEFAULT_DEVIATION_THRESHOLD_METERS = 50.0
        const val MAX_ACCEPTABLE_GPS_ACCURACY_METERS = 40f
        const val CONSECUTIVE_OFF_ROUTE_SAMPLES_REQUIRED = 3
        const val CONSECUTIVE_ON_ROUTE_SAMPLES_TO_REARM = 2
        const val REARM_DISTANCE_HYSTERESIS_FACTOR = 0.7 // 35m return distance for 50m threshold
        const val DEFAULT_DEVIATION_COOLDOWN_MS = 5_000L
        const val MAX_LOCATION_AGE_MS = 30_000L
        const val MAX_SOS_FRESH_LOCATION_AGE_MS = 60_000L
        const val BRAKING_ALERT_CHANNEL_ID = "emergency_braking_alert_channel"
        const val BRAKING_ALERT_NOTIFICATION_ID = 4201

        // Genuine Travel-Mode Routing Endpoints & Validation Constants
        const val OSM_DE_WALKING_BASE_URL = "https://routing.openstreetmap.de/routed-foot/route/v1/foot/"
        const val OSM_DE_DRIVING_BASE_URL = "https://routing.openstreetmap.de/routed-car/route/v1/driving/"
        const val PROJECT_OSRM_DRIVING_BASE_URL = "https://router.project-osrm.org/route/v1/driving/"
        const val MIN_PLAUSIBLE_WALKING_SPEED_KMH = 1.0
        const val MAX_PLAUSIBLE_WALKING_SPEED_KMH = 9.5
        const val MIN_PLAUSIBLE_DRIVING_SPEED_KMH = 3.0
        const val MAX_PLAUSIBLE_DRIVING_SPEED_KMH = 160.0
        const val MAX_ENDPOINT_SNAP_TOLERANCE_METERS = 25_000.0
        const val WALKING_ETA_UNAVAILABLE_MESSAGE = "Walking ETA unavailable — routing response failed validation."
        const val DRIVING_ETA_UNAVAILABLE_MESSAGE = "Driving ETA unavailable — routing response failed validation."

        // Stationary Safety Check Constants
        const val DEFAULT_STATIONARY_THRESHOLD_SECONDS = 120
        const val DEFAULT_STATIONARY_COUNTDOWN_SECONDS = 30
        const val MIN_STATIONARY_SAMPLES_REQUIRED = 4
        const val STATIONARY_RADIUS_METERS = 6.0f
        const val STATIONARY_REARM_MOVEMENT_METERS = 15.0f
        const val STATIONARY_REARM_SAMPLES_REQUIRED = 2

        // GPS Accuracy Thresholds & High-Frequency Navigation Request Constants
        const val DEFAULT_GOOD_GPS_ACCURACY_METERS = 15f
        const val DEFAULT_MODERATE_GPS_ACCURACY_METERS = 40f
        const val ACTIVE_NAVIGATION_LOCATION_INTERVAL_MS = 1000L
        const val ACTIVE_NAVIGATION_MIN_UPDATE_INTERVAL_MS = 500L
        const val IDLE_LOCATION_INTERVAL_MS = 2000L
        const val IDLE_MIN_UPDATE_INTERVAL_MS = 1000L
    }

    private val DEVIATION_THRESHOLD_METERS = DEFAULT_DEVIATION_THRESHOLD_METERS
    private val INACTIVITY_TIME_MS = 60000L // Legacy constant retained for binary compatibility; stationary check uses _stationaryThresholdSeconds

    private val _deviationThresholdMeters = MutableStateFlow(DEFAULT_DEVIATION_THRESHOLD_METERS)
    val deviationThresholdMeters: StateFlow<Double> = _deviationThresholdMeters

    private var consecutiveOffRouteSamples = 0
    private var consecutiveOnRouteSamples = 0
    private var isDeviationIncidentActive = false
    private var isDeviationIncidentAcknowledged = false
    private var lastDeviationAlertTimestampMs = 0L
    private var lastEvaluatedLocationTimeMs = -1L
    private var lastEvaluatedLat = Double.NaN
    private var lastEvaluatedLon = Double.NaN
    private var deviationCooldownMs = DEFAULT_DEVIATION_COOLDOWN_MS
    private var currentDeviationIncidentId = ""
    private val dispatchedDeviationSosIncidentIds = mutableSetOf<String>()
    private var deviationSosDispatchCount = 0

    val isJourneyActive: StateFlow<Boolean> = _isJourneyActive

    private val _origin = MutableStateFlow("")
    val origin: StateFlow<String> = _origin
    private val _destination = MutableStateFlow("")
    val destination: StateFlow<String> = _destination

    private val _routeEta = MutableStateFlow("")
    val routeEta: StateFlow<String> = _routeEta

    private val _routeDistance = MutableStateFlow("")
    val routeDistance: StateFlow<String> = _routeDistance

    private val _routeStepText = MutableStateFlow("Select a destination to calculate road route")
    val routeStepText: StateFlow<String> = _routeStepText

    private val _routeStepSubtext = MutableStateFlow("")
    val routeStepSubtext: StateFlow<String> = _routeStepSubtext

    private val _safetyLevel = MutableStateFlow("Ready")
    val safetyLevel: StateFlow<String> = _safetyLevel

    private val _showMovementPrompt = MutableStateFlow(false)
    val showMovementPrompt: StateFlow<Boolean> = _showMovementPrompt

    private val _movementPromptSeconds = MutableStateFlow(15)
    val movementPromptSeconds: StateFlow<Int> = _movementPromptSeconds

    private val _showDeviationWarning = MutableStateFlow(false)
    val showDeviationWarning: StateFlow<Boolean> = _showDeviationWarning

    private val _deviationWarningSeconds = MutableStateFlow(15)
    val deviationWarningSeconds: StateFlow<Int> = _deviationWarningSeconds


    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                FallDetectionService.ACTION_COUNTDOWN_STARTED -> {
                    _showCountdown.value = true
                    _countdownTime.value = intent.getIntExtra("time_left", 15)
                }
                FallDetectionService.ACTION_COUNTDOWN_TICK -> {
                    _showCountdown.value = true
                    _countdownTime.value = intent.getIntExtra("time_left", 15)
                }
                FallDetectionService.ACTION_SOS_ACTIVATED -> {
                    _showCountdown.value = false
                    _isSosActive.value = true
                }
                FallDetectionService.ACTION_ALERT_CANCELLED -> {
                    _showCountdown.value = false
                    _isSosActive.value = false
                    _isSirenActive.value = false
                    turnOffFlashlight()
                }
                FallDetectionService.ACTION_SIREN_STATE_CHANGED -> {
                    _isSirenActive.value = intent.getBooleanExtra("is_playing", false)
                }
            }
        }
    }

    init {
        val prefs = application.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        _overspeedThresholdKmh.value = prefs.getFloat("pref_overspeed_threshold_kmh", 80f)
        _emergencyBrakingEnabled.value = prefs.getBoolean("pref_emergency_braking_enabled", false)
        _emergencyBrakingCountdownSeconds.value = prefs.getInt("pref_eb_countdown_seconds", 20).coerceIn(10, 60)
        _emergencyBrakingDecelThresholdMps2.value = prefs.getFloat(
            "pref_eb_decel_threshold_mps2",
            EmergencyBrakingDetector.DEFAULT_MIN_DECEL_MPS2
        ).coerceIn(3.0f, 12.0f)
        _emergencyBrakingSpeedDropKmh.value = prefs.getFloat(
            "pref_eb_speed_drop_kmh",
            EmergencyBrakingDetector.DEFAULT_MIN_SPEED_DROP_KMH
        ).coerceIn(15.0f, 60.0f)

        // Stationary Safety Check is strictly DISABLED by default unless explicitly enabled by user
        val stationaryEnabled = prefs.getBoolean("pref_stationary_safety_check_enabled", false)
        _stationarySafetyCheckEnabled.value = stationaryEnabled
        _stationaryThresholdSeconds.value = prefs.getInt(
            "pref_stationary_threshold_seconds",
            DEFAULT_STATIONARY_THRESHOLD_SECONDS
        ).coerceIn(60, 600)
        _stationaryCountdownSeconds.value = prefs.getInt(
            "pref_stationary_countdown_seconds",
            DEFAULT_STATIONARY_COUNTDOWN_SECONDS
        ).coerceIn(10, 60)
        _stationaryAlertRemainingSeconds.value = _stationaryCountdownSeconds.value
        _stationarySafetyState.value = if (stationaryEnabled) StationarySafetyState.MONITORING else StationarySafetyState.DISABLED

        _isVoiceGuidanceEnabled.value = prefs.getBoolean("pref_voice_guidance_enabled", true)
        _isVoiceMuted.value = prefs.getBoolean("pref_voice_guidance_muted", false)
        _voiceGuidanceStatusText.value = when {
            !_isVoiceGuidanceEnabled.value -> "Voice guidance OFF"
            _isVoiceMuted.value -> "Voice guidance Muted"
            else -> "Voice guidance ready"
        }

        emergencyBrakingDetector.isFeatureEnabled = _emergencyBrakingEnabled.value
        emergencyBrakingDetector.minDecelRateMps2 = _emergencyBrakingDecelThresholdMps2.value
        emergencyBrakingDetector.minSpeedDropKmh = _emergencyBrakingSpeedDropKmh.value

        try {
            sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accelSensor != null) {
                sensorManager?.registerListener(brakingAccelListener, accelSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        } catch (e: Exception) {
            Log.w("MainViewModel", "Accelerometer sensor registration skipped", e)
        }

        val filter = IntentFilter().apply {
            addAction(FallDetectionService.ACTION_COUNTDOWN_STARTED)
            addAction(FallDetectionService.ACTION_COUNTDOWN_TICK)
            addAction(FallDetectionService.ACTION_SOS_ACTIVATED)
            addAction(FallDetectionService.ACTION_ALERT_CANCELLED)
            addAction(FallDetectionService.ACTION_SIREN_STATE_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            application,
            serviceReceiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        
        viewModelScope.launch {
            auth.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                if (user != null) {
                    syncContactsFromFirebase(user.uid)
                }
            }
        }

        viewModelScope.launch {
            contacts.collect { contactList ->
                val user = auth.currentUser
                if (user != null && contactList.isNotEmpty()) {
                    syncContactsToFirebase(user.uid, contactList)
                }
            }
        }
    }
    
    private fun syncContactsFromFirebase(uid: String) {
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                viewModelScope.launch {
                    try {
                        val localContacts = contactsDao.getAllContacts().first()
                        if (localContacts.isEmpty() && doc.exists() && doc.contains("emergencyContacts")) {
                            val remoteContactsList = doc.get("emergencyContacts") as? List<Map<String, Any>>
                            remoteContactsList?.forEach { map ->
                                val name = map["name"] as? String ?: return@forEach
                                val phone = map["phoneNumber"] as? String ?: return@forEach
                                val rel = map["relationship"] as? String ?: return@forEach
                                val email = map["email"] as? String
                                contactsDao.insertContact(EmergencyContact(name = name, phoneNumber = phone, relationship = rel, email = email))
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("MainViewModel", "Error syncing contacts from Firebase", e)
                    }
                }
            }
    }
    
    private fun syncContactsToFirebase(uid: String, contactList: List<EmergencyContact>) {
        val mappedContacts = contactList.map { 
            mapOf(
                "name" to it.name,
                "phoneNumber" to it.phoneNumber,
                "relationship" to it.relationship,
                "email" to (it.email ?: "")
            )
        }
        firestore.collection("users").document(uid)
            .set(mapOf("emergencyContacts" to mappedContacts), com.google.firebase.firestore.SetOptions.merge())
            .addOnFailureListener { e -> Log.e("MainViewModel", "Failed to sync to Firebase", e) }
    }

    override fun onCleared() {
        super.onCleared()
        brakingCountdownJob?.cancel()
        stationaryCountdownJob?.cancel()
        stopOrientationSensorTracking()
        tts?.stop()
        tts?.shutdown()
        try {
            sensorManager?.unregisterListener(brakingAccelListener)
        } catch (e: Exception) {
            Log.w("MainViewModel", "Error unregistering accelerometer listener", e)
        }
        try {
            getApplication<Application>().unregisterReceiver(serviceReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setStationarySafetyCheckEnabled(enabled: Boolean) {
        _stationarySafetyCheckEnabled.value = enabled
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pref_stationary_safety_check_enabled", enabled).apply()
        if (!enabled) {
            stationaryCountdownJob?.cancel()
            stationaryCountdownJob = null
            _stationarySafetyState.value = StationarySafetyState.DISABLED
            _showMovementPrompt.value = false
            isInactiveWarning.value = false
            _stationaryIncidentId.value = null
            stationaryAnchorLocation = null
            stationaryCandidateStartTimeMs = 0L
            stationaryCandidateSamples = 0
            lastStationaryEvaluatedTimeMs = -1L
            consecutiveMovingSamplesAfterStationary = 0
            if (_safetyLevel.value == "Stationary Alert") {
                _safetyLevel.value = if (_isJourneyActive.value) "High" else "Ready"
            }
        } else {
            stationaryAnchorLocation = _currentLocation.value
            stationaryCandidateStartTimeMs = System.currentTimeMillis()
            stationaryCandidateSamples = 0
            lastStationaryEvaluatedTimeMs = -1L
            consecutiveMovingSamplesAfterStationary = 0
            _stationarySafetyState.value = StationarySafetyState.MONITORING
        }
    }

    fun setStationaryThresholdSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(60, 600)
        _stationaryThresholdSeconds.value = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt("pref_stationary_threshold_seconds", clamped).apply()
    }

    fun setStationaryCountdownSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(10, 60)
        _stationaryCountdownSeconds.value = clamped
        _stationaryAlertRemainingSeconds.value = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt("pref_stationary_countdown_seconds", clamped).apply()
    }

    internal fun recordStationaryAccelerometerMagnitudeG(magG: Float, timestampMs: Long) {
        latestStationaryAccelMagnitudeG = magG
        lastStationaryAccelTimestampMs = timestampMs
    }

    internal fun resetStationarySafetyState(preserveAlertCountsForTest: Boolean = false) {
        stationaryCountdownJob?.cancel()
        stationaryCountdownJob = null
        stationaryAnchorLocation = null
        stationaryCandidateStartTimeMs = 0L
        stationaryCandidateSamples = 0
        lastStationaryEvaluatedTimeMs = -1L
        consecutiveMovingSamplesAfterStationary = 0
        _stationaryIncidentId.value = null
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        _stationaryAlertRemainingSeconds.value = _stationaryCountdownSeconds.value
        if (!preserveAlertCountsForTest) {
            stationaryAlertCount = 0
            stationarySosDispatchCount = 0
            dispatchedStationarySosIncidentIds.clear()
            acknowledgedStationaryIncidentIds.clear()
            cancelledStationaryIncidentIds.clear()
        }
        _stationarySafetyState.value = if (_stationarySafetyCheckEnabled.value) {
            StationarySafetyState.MONITORING
        } else {
            StationarySafetyState.DISABLED
        }
    }

    fun getStationaryAlertCount(): Int = stationaryAlertCount

    fun getStationarySosDispatchCount(): Int = stationarySosDispatchCount

    /**
     * Explicit Stationary Safety Check state machine:
     * States: DISABLED, MONITORING, CANDIDATE, ALERT_ACTIVE, ACKNOWLEDGED, SOS_PENDING, SOS_DISPATCHED, CANCELLED.
     * - Strictly disabled by default; when disabled, never runs stationary logic, never opens "No Movement Detected",
     *   and never dispatches SOS from stationary duration.
     * - When explicitly enabled by the user:
     *   1. Requires an active journey, enabled location services, fresh GPS fix (<= 30s age), and accurate GPS fix (<= 40m).
     *   2. Does not assume stationary from a single 0.0 km/h sample; requires >= 4 consecutive accurate samples within
     *      <= 6.0m radius spanning at least [_stationaryThresholdSeconds] seconds, and checks accelerometer motion when available.
     *   3. Creates one incident ID per genuine stationary event and shows at most one alert per incident.
     */
    internal fun evaluateLocationForStationarySafety(
        location: Location,
        speedKmh: Float = _currentSpeed.value,
        nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()
    ) {
        if (!_stationarySafetyCheckEnabled.value) {
            _stationarySafetyState.value = StationarySafetyState.DISABLED
            _showMovementPrompt.value = false
            isInactiveWarning.value = false
            return
        }

        if (!_isJourneyActive.value || !_isLocationServicesEnabled.value) {
            return
        }

        // Require fresh and accurate GPS measurement
        if (!location.hasAccuracy() || location.accuracy <= 0f || location.accuracy > MAX_ACCEPTABLE_GPS_ACCURACY_METERS) {
            return
        }
        if (location.time <= 0L || (nowMs > location.time && (nowMs - location.time) > MAX_LOCATION_AGE_MS)) {
            return
        }

        // Ignore duplicate timestamp sample
        if (location.time == lastStationaryEvaluatedTimeMs) {
            return
        }
        lastStationaryEvaluatedTimeMs = location.time

        // Check accelerometer evidence when recent and reliable (within last 5 seconds)
        val hasRecentReliableAccel = lastStationaryAccelTimestampMs > 0L &&
            nowMs >= lastStationaryAccelTimestampMs &&
            (nowMs - lastStationaryAccelTimestampMs) <= 5_000L
        val isAccelerometerShowingActiveMotion = hasRecentReliableAccel &&
            abs(latestStationaryAccelMagnitudeG - 1.0f) > 0.25f

        if (isAccelerometerShowingActiveMotion) {
            // Device sensor confirms physical movement even if GPS speed reads 0.0 km/h
            if (_stationarySafetyState.value == StationarySafetyState.CANDIDATE ||
                _stationarySafetyState.value == StationarySafetyState.MONITORING
            ) {
                _stationarySafetyState.value = StationarySafetyState.MONITORING
                stationaryAnchorLocation = location
                stationaryCandidateStartTimeMs = nowMs
                stationaryCandidateSamples = 1
            }
            return
        }

        val anchor = stationaryAnchorLocation
        if (anchor == null) {
            stationaryAnchorLocation = location
            stationaryCandidateStartTimeMs = nowMs
            stationaryCandidateSamples = 1
            _stationarySafetyState.value = if (speedKmh < 1.5f) {
                StationarySafetyState.CANDIDATE
            } else {
                StationarySafetyState.MONITORING
            }
            return
        }

        val distFromAnchorMeters = location.distanceTo(anchor)
        val isMovingSample = distFromAnchorMeters > STATIONARY_RADIUS_METERS || speedKmh >= 1.5f

        if (isMovingSample) {
            when (_stationarySafetyState.value) {
                StationarySafetyState.ACKNOWLEDGED,
                StationarySafetyState.CANCELLED,
                StationarySafetyState.SOS_DISPATCHED -> {
                    if (distFromAnchorMeters >= STATIONARY_REARM_MOVEMENT_METERS) {
                        consecutiveMovingSamplesAfterStationary++
                        if (consecutiveMovingSamplesAfterStationary >= STATIONARY_REARM_SAMPLES_REQUIRED) {
                            _stationarySafetyState.value = StationarySafetyState.MONITORING
                            _stationaryIncidentId.value = null
                            stationaryAnchorLocation = location
                            stationaryCandidateStartTimeMs = nowMs
                            stationaryCandidateSamples = 1
                            consecutiveMovingSamplesAfterStationary = 0
                            isInactiveWarning.value = false
                            _showMovementPrompt.value = false
                            if (_safetyLevel.value == "Stationary Alert") {
                                _safetyLevel.value = "High"
                            }
                        }
                    } else {
                        consecutiveMovingSamplesAfterStationary = 0
                    }
                }
                StationarySafetyState.MONITORING,
                StationarySafetyState.CANDIDATE -> {
                    _stationarySafetyState.value = StationarySafetyState.MONITORING
                    stationaryAnchorLocation = location
                    stationaryCandidateStartTimeMs = nowMs
                    stationaryCandidateSamples = 1
                    consecutiveMovingSamplesAfterStationary = 0
                    isInactiveWarning.value = false
                }
                else -> {
                    // While ALERT_ACTIVE or SOS_PENDING, explicit user action or countdown governs resolution
                }
            }
            return
        }

        // User sample is within stationary radius (<= 6.0m and speed < 1.5 km/h)
        consecutiveMovingSamplesAfterStationary = 0

        when (_stationarySafetyState.value) {
            StationarySafetyState.ALERT_ACTIVE,
            StationarySafetyState.ACKNOWLEDGED,
            StationarySafetyState.SOS_PENDING,
            StationarySafetyState.SOS_DISPATCHED,
            StationarySafetyState.CANCELLED -> {
                // Never reopen the alert or create a duplicate incident while in the same stationary episode
                return
            }
            StationarySafetyState.DISABLED -> {
                return
            }
            StationarySafetyState.MONITORING,
            StationarySafetyState.CANDIDATE -> {
                stationaryCandidateSamples++
                val stationaryDurationMs = (nowMs - stationaryCandidateStartTimeMs).coerceAtLeast(0L)
                val thresholdMs = _stationaryThresholdSeconds.value.coerceAtLeast(60) * 1000L

                if (stationaryCandidateSamples >= MIN_STATIONARY_SAMPLES_REQUIRED && stationaryDurationMs >= thresholdMs) {
                    stationaryAlertCount++
                    val incidentId = "stationary_${nowMs}_$stationaryAlertCount"
                    _stationaryIncidentId.value = incidentId
                    _stationarySafetyState.value = StationarySafetyState.ALERT_ACTIVE
                    _stationaryAlertRemainingSeconds.value = _stationaryCountdownSeconds.value
                    isInactiveWarning.value = true
                    _showMovementPrompt.value = true
                    _safetyLevel.value = "Stationary Alert"
                    startStationaryAlertCountdown(incidentId)
                } else if (stationaryCandidateSamples >= 2) {
                    _stationarySafetyState.value = StationarySafetyState.CANDIDATE
                }
            }
        }
    }

    private fun startStationaryAlertCountdown(incidentId: String) {
        stationaryCountdownJob?.cancel()
        val countdownSecs = _stationaryCountdownSeconds.value.coerceIn(10, 60)
        _stationaryAlertRemainingSeconds.value = countdownSecs
        stationaryCountdownJob = viewModelScope.launch {
            var remaining = countdownSecs
            while (remaining > 0 &&
                _stationarySafetyCheckEnabled.value &&
                _stationaryIncidentId.value == incidentId &&
                _stationarySafetyState.value == StationarySafetyState.ALERT_ACTIVE
            ) {
                kotlinx.coroutines.delay(1000L)
                remaining -= 1
                _stationaryAlertRemainingSeconds.value = remaining
            }
            if (_stationarySafetyCheckEnabled.value &&
                _stationaryIncidentId.value == incidentId &&
                _stationarySafetyState.value == StationarySafetyState.ALERT_ACTIVE &&
                remaining <= 0
            ) {
                triggerStationarySos()
            }
        }
    }

    fun setEmergencyBrakingEnabled(enabled: Boolean) {
        _emergencyBrakingEnabled.value = enabled
        emergencyBrakingDetector.isFeatureEnabled = enabled
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pref_emergency_braking_enabled", enabled).apply()
        if (!enabled) {
            emergencyBrakingDetector.reset()
        }
    }

    fun setEmergencyBrakingCountdownSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(10, 60)
        _emergencyBrakingCountdownSeconds.value = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putInt("pref_eb_countdown_seconds", clamped).apply()
    }

    fun setEmergencyBrakingDecelThreshold(thresholdMps2: Float) {
        setEmergencyBrakingDecelThresholdMps2(thresholdMps2)
    }

    fun setEmergencyBrakingDecelThresholdMps2(thresholdMps2: Float) {
        val clamped = thresholdMps2.coerceIn(3.0f, 12.0f)
        _emergencyBrakingDecelThresholdMps2.value = clamped
        emergencyBrakingDetector.minDecelRateMps2 = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putFloat("pref_eb_decel_threshold_mps2", clamped).apply()
    }

    fun setEmergencyBrakingSpeedDropKmh(dropKmh: Float) {
        val clamped = dropKmh.coerceIn(15.0f, 60.0f)
        _emergencyBrakingSpeedDropKmh.value = clamped
        emergencyBrakingDetector.minSpeedDropKmh = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putFloat("pref_eb_speed_drop_kmh", clamped).apply()
    }

    fun setLocationOnlyMode(enabled: Boolean) {
        _isLocationOnlyMode.value = enabled
    }

    fun canStartJourney(): Boolean {
        val hasValidRoute = _destinationGeoPoint.value != null &&
            _routePoints.value.size >= 2 &&
            _totalJourneyDistance.value > 0.0
        val hasLocationOnlyReady = _isLocationOnlyMode.value && _currentLocation.value != null
        return hasValidRoute || hasLocationOnlyReady
    }

    internal fun setCurrentLocationForTest(location: Location?) {
        _currentLocation.value = location
        _locationAccuracy.value = if (location?.hasAccuracy() == true) location.accuracy else null
        updateDirectDistance()
        if (location != null) {
            updateRemainingRoadDistance(location)
        }
    }

    private fun getCurrentDisplaySurfaceRotation(): Int {
        displayRotationOverrideForTest?.let { return it }
        return try {
            val dm = getApplication<Application>().getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay( android.view.Display.DEFAULT_DISPLAY)
            display?.rotation ?: Surface.ROTATION_0
        } catch (_: Exception) {
            try {
                @Suppress("DEPRECATION")
                val wm = getApplication<Application>().getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                @Suppress("DEPRECATION")
                wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            } catch (_: Exception) {
                Surface.ROTATION_0
            }
        }
    }

    private fun computeMagneticDeclinationDegrees(location: Location? = _currentLocation.value): Float {
        if (location == null) return 0f
        return try {
            val geoField = GeomagneticField(
                location.latitude.toFloat(),
                location.longitude.toFloat(),
                if (location.hasAltitude()) location.altitude.toFloat() else 0f,
                if (location.time > 0L) location.time else System.currentTimeMillis()
            )
            if (geoField.declination.isFinite()) geoField.declination else 0f
        } catch (_: Exception) {
            0f
        }
    }

    /**
     * Lifecycle-aware registration of Android device orientation sensors:
     * 1. [Sensor.TYPE_ROTATION_VECTOR] (preferred)
     * 2. [Sensor.TYPE_GAME_ROTATION_VECTOR] (responsive relative orientation fallback)
     * 3. [Sensor.TYPE_ACCELEROMETER] + [Sensor.TYPE_MAGNETIC_FIELD] (fallback if rotation vector sensors are absent)
     */
    fun startOrientationSensorTracking(preferredSensorTypeOverrideForTest: Int? = null): Boolean {
        stopOrientationSensorTracking()
        val sm = sensorManager ?: (getApplication<Application>().getSystemService(Context.SENSOR_SERVICE) as? SensorManager).also {
            sensorManager = it
        }
        if (sm == null) {
            _isOrientationSensorRegistered.value = false
            _activeOrientationSensorType.value = null
            return false
        }

        hasFallbackGravity = false
        hasFallbackGeomagnetic = false

        try {
            val rotationVecSensor = if (preferredSensorTypeOverrideForTest == null || preferredSensorTypeOverrideForTest == Sensor.TYPE_ROTATION_VECTOR) {
                sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            } else null

            if (rotationVecSensor != null) {
                val ok = sm.registerListener(
                    orientationSensorListener,
                    rotationVecSensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
                if (ok) {
                    _isOrientationSensorRegistered.value = true
                    _activeOrientationSensorType.value = Sensor.TYPE_ROTATION_VECTOR
                    return true
                }
            }

            val gameRotationSensor = if (preferredSensorTypeOverrideForTest == null || preferredSensorTypeOverrideForTest == Sensor.TYPE_GAME_ROTATION_VECTOR) {
                sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            } else null

            if (gameRotationSensor != null) {
                val ok = sm.registerListener(
                    orientationSensorListener,
                    gameRotationSensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
                if (ok) {
                    _isOrientationSensorRegistered.value = true
                    _activeOrientationSensorType.value = Sensor.TYPE_GAME_ROTATION_VECTOR
                    return true
                }
            }

            val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (accelSensor != null && magSensor != null) {
                val okAccel = sm.registerListener(
                    orientationSensorListener,
                    accelSensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
                val okMag = sm.registerListener(
                    orientationSensorListener,
                    magSensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
                if (okAccel && okMag) {
                    _isOrientationSensorRegistered.value = true
                    _activeOrientationSensorType.value = Sensor.TYPE_MAGNETIC_FIELD
                    return true
                } else {
                    sm.unregisterListener(orientationSensorListener)
                }
            }
        } catch (e: Exception) {
            Log.w("MainViewModel", "Orientation sensor registration failed", e)
        }

        _isOrientationSensorRegistered.value = false
        _activeOrientationSensorType.value = null
        return false
    }

    /**
     * Unregisters device orientation sensors when navigation ends or the map screen is paused/inactive.
     */
    fun stopOrientationSensorTracking() {
        try {
            sensorManager?.unregisterListener(orientationSensorListener)
        } catch (e: Exception) {
            Log.w("MainViewModel", "Orientation sensor unregistration failed", e)
        }
        _isOrientationSensorRegistered.value = false
        _activeOrientationSensorType.value = null
        hasFallbackGravity = false
        hasFallbackGeomagnetic = false
    }

    internal fun processRotationVectorSample(
        rotationVector: FloatArray,
        accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
        applyMagneticDeclination: Boolean = true,
        surfaceRotation: Int = getCurrentDisplaySurfaceRotation(),
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || rotationVector.size < 3) {
            onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
            return
        }
        val trimmedVector = if (rotationVector.size > 4) rotationVector.copyOf(4) else rotationVector
        try {
            SensorManager.getRotationMatrixFromVector(rotationMatrixBuffer, trimmedVector)
            processOrientationRotationMatrix(
                rotationMatrix = rotationMatrixBuffer,
                accuracy = accuracy,
                applyMagneticDeclination = applyMagneticDeclination,
                surfaceRotation = surfaceRotation,
                nowMs = nowMs
            )
        } catch (_: Exception) {
            onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
        }
    }

    internal fun processOrientationRotationMatrix(
        rotationMatrix: FloatArray,
        accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
        applyMagneticDeclination: Boolean = true,
        surfaceRotation: Int = getCurrentDisplaySurfaceRotation(),
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
            return
        }
        val declination = if (applyMagneticDeclination) computeMagneticDeclinationDegrees() else 0f
        val azimuthDeg = com.example.utils.GeoUtils.extractDisplayAdjustedAzimuthDegrees(
            rotationMatrix = rotationMatrix,
            surfaceRotation = surfaceRotation,
            declinationDegrees = declination
        )
        if (azimuthDeg == null || !azimuthDeg.isFinite()) {
            onDeviceOrientationSensorHeading(Float.NaN, SensorManager.SENSOR_STATUS_UNRELIABLE, nowMs)
            return
        }
        onDeviceOrientationSensorHeading(azimuthDeg, accuracy, nowMs)
    }

    /**
     * Processes a device orientation heading sample in near real time without waiting for the next GPS fix.
     * - Filters sensor noise and interpolates across `0°/360°` via the shortest angular arc.
     * - Keeps GPS position ([_currentLocation]), device orientation ([_deviceOrientationHeadingDegrees]),
     *   and GPS travel course ([_gpsTravelCourseDegrees]) strictly separate.
     * - Immediately rotates the blue navigation arrow when stationary or walking/moving slowly.
     * - Preserves the last valid heading without random rotation when sensor readings are unreliable.
     */
    fun onDeviceOrientationSensorHeading(
        rawHeadingDegrees: Float,
        accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || !rawHeadingDegrees.isFinite()) {
            isLatestSensorHeadingReliable = false
            val held = lastValidNavigationBearingDegrees
            if (held != null) {
                _navigationBearingDegrees.value = held
                _isBearingAvailable.value = true
                _bearingStatusText.value = "Sensor unreliable (Held Heading ${held.toInt()}°)"
            } else {
                _isBearingAvailable.value = false
                _bearingStatusText.value = "Bearing unavailable (sensor unreliable)"
            }
            return
        }

        val filteredHeading = com.example.utils.GeoUtils.filterOrientationHeadingDegrees(
            rawHeadingDegrees = rawHeadingDegrees,
            previousFilteredDegrees = latestSensorHeadingDegrees
        )
        latestSensorHeadingDegrees = filteredHeading
        _deviceOrientationHeadingDegrees.value = filteredHeading
        lastSensorHeadingTimestampMs = nowMs
        isLatestSensorHeadingReliable = true

        // If user is moving at vehicle/fast speed (>= 9.0 km/h) with a recent reliable GPS course,
        // keep GPS travel course as the primary navigation direction; otherwise use real-time device orientation
        // so turning the phone left or right rotates the blue arrow immediately.
        val isHighSpeedGpsCourseActive = _isSpeedReliable.value &&
            _currentSpeed.value >= 9.0f &&
            lastGpsCourseBearingDegrees != null &&
            lastGpsCourseTimestampMs > 0L &&
            (nowMs - lastGpsCourseTimestampMs) in 0L..4_000L

        if (!isHighSpeedGpsCourseActive) {
            _previousNavigationBearingDegrees.value = _navigationBearingDegrees.value ?: filteredHeading
            _navigationBearingDegrees.value = filteredHeading
            lastValidNavigationBearingDegrees = filteredHeading
            _isBearingAvailable.value = true
            _bearingStatusText.value = "Compass Heading ${filteredHeading.toInt()}°"
        }
    }

    /**
     * Computes a reliable navigation pointer bearing in degrees [0, 360) from a GPS [Location],
     * optional [previous] valid location, and optional [sensorHeadingDeg].
     *
     * - Rejects poor GPS accuracy (> 40m).
     * - Keeps GPS position, device orientation heading, and GPS course separate:
     *   - When moving at reliable speed, computes GPS travel course from hardware bearing or consecutive fixes.
     *   - When stationary or walking slowly with an active reliable orientation sensor, uses device orientation
     *     so the arrow responds immediately to phone rotation.
     *   - When stationary without an active orientation sensor (or when sensor is unreliable), holds
     *     [lastValidNavigationBearingDegrees] so the arrow never rotates randomly or snaps to 0°.
     */
    internal fun computeNavigationBearing(
        current: Location,
        previous: Location?,
        sensorHeadingDeg: Float? = latestSensorHeadingDegrees,
        nowMs: Long = if (current.time > 0L) current.time else System.currentTimeMillis()
    ): Pair<Float?, String> {
        if (current.hasAccuracy() && (current.accuracy <= 0f || current.accuracy > MAX_ACCEPTABLE_GPS_ACCURACY_METERS)) {
            return Pair(null, "Bearing unavailable (low GPS accuracy ±${current.accuracy.toInt()}m)")
        }

        val hasActiveRealtimeSensor = isLatestSensorHeadingReliable &&
            sensorHeadingDeg != null &&
            sensorHeadingDeg.isFinite() &&
            lastSensorHeadingTimestampMs > 0L &&
            abs(nowMs - lastSensorHeadingTimestampMs) <= 5_000L

        val movedMeters = if (previous != null) current.distanceTo(previous) else 0f
        val isStationaryAfterMovement = previous != null &&
            movedMeters < 2.0f &&
            (!current.hasSpeed() || current.speed < 0.5f)

        if (isStationaryAfterMovement) {
            // If an active, reliable device orientation sensor is present, allow the arrow to respond
            // to the phone's physical orientation even after the user stops walking.
            if (hasActiveRealtimeSensor && sensorHeadingDeg != null) {
                val normalized = ((sensorHeadingDeg % 360f) + 360f) % 360f
                lastValidNavigationBearingDegrees = normalized
                return Pair(normalized, "Compass Heading ${normalized.toInt()}°")
            }
            val heldBearing = lastValidNavigationBearingDegrees
            if (heldBearing != null) {
                return Pair(heldBearing, "Stationary (Held Heading ${heldBearing.toInt()}°)")
            }
            if (sensorHeadingDeg != null && !sensorHeadingDeg.isNaN() && !sensorHeadingDeg.isInfinite()) {
                val normalized = ((sensorHeadingDeg % 360f) + 360f) % 360f
                lastValidNavigationBearingDegrees = normalized
                return Pair(normalized, "Compass Heading ${normalized.toInt()}°")
            }
            return Pair(null, "Bearing unavailable (stationary)")
        }

        // Compute GPS travel course when moving
        var gpsCourseDeg: Float? = null
        var gpsCourseLabel: String? = null

        // 1. Hardware GPS course-over-ground bearing when available and not stationary noise
        if (current.hasBearing()) {
            val isMovingOrExplicit = !current.hasSpeed() || current.speed >= 0.5f
            if (isMovingOrExplicit && !current.bearing.isNaN() && !current.bearing.isInfinite()) {
                val normalized = ((current.bearing % 360f) + 360f) % 360f
                gpsCourseDeg = normalized
                gpsCourseLabel = "GPS Bearing ${normalized.toInt()}°"
            }
        }

        // 2. Derived geographic movement bearing between consecutive accurate GPS fixes
        if (gpsCourseDeg == null && previous != null) {
            val prevAccOk = !previous.hasAccuracy() || (previous.accuracy > 0f && previous.accuracy <= MAX_ACCEPTABLE_GPS_ACCURACY_METERS)
            val dtMs = current.time - previous.time
            if (prevAccOk && dtMs in 200L..30_000L) {
                val curAcc = if (current.hasAccuracy()) current.accuracy else 8f
                val prvAcc = if (previous.hasAccuracy()) previous.accuracy else 8f
                val minMoveMeters = max(2.0f, min(3.5f, (curAcc + prvAcc) * 0.25f))
                if (movedMeters >= minMoveMeters) {
                    val courseDeg = com.example.utils.GeoUtils.computeBearingDegrees(
                        GeoPoint(previous.latitude, previous.longitude),
                        GeoPoint(current.latitude, current.longitude)
                    )
                    gpsCourseDeg = courseDeg
                    gpsCourseLabel = "Movement Course ${courseDeg.toInt()}°"
                }
            }
        }

        if (gpsCourseDeg != null) {
            _gpsTravelCourseDegrees.value = gpsCourseDeg
            lastGpsCourseBearingDegrees = gpsCourseDeg
            lastGpsCourseTimestampMs = nowMs
        }

        // When walking slowly (< 2.5 m/s) with an active reliable device orientation sensor,
        // use the device orientation heading so turning the phone while walking immediately directs the arrow.
        val isWalkingOrSlow = !current.hasSpeed() || current.speed < 2.5f
        if (hasActiveRealtimeSensor && isWalkingOrSlow && sensorHeadingDeg != null) {
            val normalized = ((sensorHeadingDeg % 360f) + 360f) % 360f
            lastValidNavigationBearingDegrees = normalized
            return Pair(normalized, "Compass Heading ${normalized.toInt()}°")
        }

        if (gpsCourseDeg != null && gpsCourseLabel != null) {
            lastValidNavigationBearingDegrees = gpsCourseDeg
            return Pair(gpsCourseDeg, gpsCourseLabel)
        }

        // 3. Supported device orientation sensor heading when available and GPS accuracy is valid
        if (sensorHeadingDeg != null && !sensorHeadingDeg.isNaN() && !sensorHeadingDeg.isInfinite()) {
            val normalized = ((sensorHeadingDeg % 360f) + 360f) % 360f
            lastValidNavigationBearingDegrees = normalized
            return Pair(normalized, "Compass Heading ${normalized.toInt()}°")
        }

        // 4. Retain last valid navigation heading if one was already established
        val heldBearing = lastValidNavigationBearingDegrees
        if (heldBearing != null) {
            return Pair(heldBearing, "Held Heading ${heldBearing.toInt()}°")
        }

        return Pair(null, "Bearing unavailable (stationary)")
    }

    /**
     * Smoothly interpolates the live GPS arrow position and bearing between the previous valid GPS
     * location/bearing and the latest GPS location/bearing for [fraction] in [0f, 1f].
     */
    fun getInterpolatedNavigationState(fraction: Float): Pair<GeoPoint?, Float?> {
        val currentLoc = _currentLocation.value ?: return Pair(null, null)
        val targetPt = GeoPoint(currentLoc.latitude, currentLoc.longitude)
        val startPt = _previousNavigationGeoPoint.value ?: targetPt
        val interpPt = com.example.utils.GeoUtils.interpolateGeoPoint(startPt, targetPt, fraction)

        val targetBrg = _navigationBearingDegrees.value
        val startBrg = _previousNavigationBearingDegrees.value ?: targetBrg
        val interpBrg = if (startBrg != null && targetBrg != null) {
            com.example.utils.GeoUtils.interpolateBearingDegrees(startBrg, targetBrg, fraction)
        } else {
            targetBrg
        }
        return Pair(interpPt, interpBrg)
    }

    internal fun setSensorHeadingForTest(headingDegrees: Float?, nowMs: Long = System.currentTimeMillis()) {
        if (headingDegrees == null) {
            latestSensorHeadingDegrees = null
            _deviceOrientationHeadingDegrees.value = null
            isLatestSensorHeadingReliable = false
            lastSensorHeadingTimestampMs = 0L
        } else {
            onDeviceOrientationSensorHeading(headingDegrees, SensorManager.SENSOR_STATUS_ACCURACY_HIGH, nowMs)
        }
    }

    fun onUserManualMapInteraction() {
        if (_isMapFollowModeEnabled.value) {
            _isMapFollowModeEnabled.value = false
        }
    }

    fun recenterCameraOnCurrentLocation(): Boolean {
        _isMapFollowModeEnabled.value = true
        val loc = _currentLocation.value
        if (loc != null) {
            _cameraCenterTarget.value = GeoPoint(loc.latitude, loc.longitude)
            return true
        }
        val orig = _originGeoPoint.value
        if (orig != null) {
            _cameraCenterTarget.value = orig
        }
        return false
    }

    internal fun updateRemainingRoadDistance(location: Location) {
        val activeRoute = _routePoints.value
        if (activeRoute.size < 2) {
            _remainingRoadDistanceKm.value = null
            return
        }
        if (location.hasAccuracy() && (location.accuracy <= 0f || location.accuracy > MAX_ACCEPTABLE_GPS_ACCURACY_METERS)) {
            return
        }
        val currentPt = GeoPoint(location.latitude, location.longitude)
        val maxSnap = max(150.0, _deviationThresholdMeters.value * 2.5)
        val remainingMeters = com.example.utils.GeoUtils.calculateRemainingRouteDistanceMeters(
            point = currentPt,
            polyline = activeRoute,
            maxSnapDistanceMeters = maxSnap
        )
        _remainingRoadDistanceKm.value = remainingMeters?.let { it / 1000.0 }
    }

    fun setGpsAccuracyThresholds(goodMeters: Float, moderateMeters: Float) {
        val clampedGood = goodMeters.coerceIn(3f, 50f)
        val clampedModerate = moderateMeters.coerceIn(clampedGood + 5f, 150f)
        _goodGpsAccuracyThresholdMeters.value = clampedGood
        _moderateGpsAccuracyThresholdMeters.value = clampedModerate
        val loc = _currentLocation.value
        val acc = _locationAccuracy.value
        if (loc == null) {
            _gpsAccuracyStatusLabel.value = "Waiting for GPS"
            _isGpsSignalWeakWarning.value = false
        } else if (acc != null) {
            val label = when {
                !_isLocationServicesEnabled.value -> "Waiting for GPS"
                !_hasPreciseLocationPermission.value -> "Weak GPS signal"
                acc <= clampedGood -> "Good GPS signal"
                acc <= clampedModerate -> "Moderate GPS signal"
                else -> "Weak GPS signal"
            }
            _gpsAccuracyStatusLabel.value = label
            _isGpsSignalWeakWarning.value = label == "Weak GPS signal"
            _gpsStatusText.value = "$label (±${acc.toInt()}m)"
        }
    }

    fun setGoogleMapTypeMode(mode: String) {
        val normalized = mode.trim().uppercase(Locale.US)
        if (normalized in setOf("SATELLITE", "HYBRID", "NORMAL", "TERRAIN")) {
            _googleMapTypeMode.value = normalized
        }
    }

    internal fun setPreciseLocationPermissionForTest(hasFine: Boolean) {
        _hasPreciseLocationPermission.value = hasFine
    }

    /**
     * Unified GPS location update processor used by live FusedLocationProviderClient callbacks
     * and deterministic unit/Robolectric tests.
     * - Reads actual horizontal accuracy from [Location.getAccuracy] without fabricating accuracy.
     * - Rejects invalid coordinates (`NaN`, `(0,0)`, negative/zero accuracy) and impossible GPS jumps.
     * - Retains the last reliable position on weak/inaccurate fixes so the blue arrow does not jump off-route,
     *   while honestly reporting the measured weak accuracy and status label.
     */
    internal fun updateGpsNavigationFix(
        location: Location,
        nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()
    ) {
        if (!com.example.utils.GeoUtils.isValidGpsLocation(location)) {
            _gpsAccuracyStatusLabel.value = if (_currentLocation.value == null) "Waiting for GPS" else "Weak GPS signal"
            _isGpsSignalWeakWarning.value = true
            _gpsStatusText.value = "Weak GPS signal (Invalid Fix Rejected)"
            _isSpeedReliable.value = false
            return
        }

        val prevValid = previousValidLocation
        val acc = if (location.hasAccuracy()) location.accuracy else null
        val goodThreshold = _goodGpsAccuracyThresholdMeters.value
        val moderateThreshold = _moderateGpsAccuracyThresholdMeters.value
        val isFixAccurate = acc == null || (acc > 0f && acc <= moderateThreshold)
        val fixTime = if (location.time > 0L) location.time else nowMs
        val isFixFresh = location.time <= 0L || nowMs <= location.time || (nowMs - location.time) <= MAX_LOCATION_AGE_MS

        // Always record the actual measured horizontal accuracy from Location.getAccuracy()
        _locationAccuracy.value = acc

        // Reject physically impossible teleportation jumps while retaining the last reliable position
        val prevReliable = _lastReliableLocation.value
        if (isFixAccurate && isFixFresh && prevReliable != null &&
            com.example.utils.GeoUtils.isImpossibleLocationJump(prevReliable, location)
        ) {
            _rejectedImpossibleJumpCount.value += 1
            _gpsAccuracyStatusLabel.value = "Weak GPS signal"
            _isGpsSignalWeakWarning.value = true
            _gpsStatusText.value = if (acc != null) {
                "Weak GPS signal (Jump Rejected, ±${acc.toInt()}m)"
            } else {
                "Weak GPS signal (Jump Rejected)"
            }
            _isSpeedReliable.value = false
            return
        }

        // Only update live arrow coordinates from fresh, valid GPS fixes (or initial fix when none exists);
        // when accuracy degrades (> moderateThreshold) or fix is stale, retain the last reliable position briefly.
        if (_currentLocation.value == null || (isFixAccurate && isFixFresh)) {
            _previousNavigationGeoPoint.value = _currentLocation.value?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(location.latitude, location.longitude)
            _currentLocation.value = location
            if (isFixAccurate && isFixFresh) {
                _lastReliableLocation.value = location
            }
        }

        // Default "From" to user's actual current GPS position after first valid location fix
        if (!hasAutoInitializedOrigin && _originGeoPoint.value == null && (acc == null || acc <= 50f)) {
            hasAutoInitializedOrigin = true
            _originGeoPoint.value = GeoPoint(location.latitude, location.longitude)
            if (_origin.value.isBlank()) {
                _origin.value = "Current GPS (${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)})"
                reverseGeocodeOriginAsync(location.latitude, location.longitude)
            }
            updateDirectDistance()
        }

        // Update navigation pointer bearing
        val (bearingDeg, bearingStatus) = computeNavigationBearing(location, prevValid, latestSensorHeadingDegrees, nowMs)
        if (bearingDeg != null) {
            _previousNavigationBearingDegrees.value = _navigationBearingDegrees.value ?: bearingDeg
        }
        _navigationBearingDegrees.value = bearingDeg
        _isBearingAvailable.value = bearingDeg != null
        _bearingStatusText.value = bearingStatus

        // Update camera follow target if map-following mode is active and GPS fix is accurate
        if (_isMapFollowModeEnabled.value && isFixAccurate && isFixFresh) {
            _cameraCenterTarget.value = GeoPoint(location.latitude, location.longitude)
        }

        val (speedKmh, reliable) = computeFilteredSpeedKmh(
            current = location,
            previous = prevValid,
            previousSmoothedKmh = smoothedSpeedKmh
        )
        smoothedSpeedKmh = speedKmh
        _currentSpeed.value = speedKmh
        _isSpeedReliable.value = reliable
        if (reliable && isFixFresh) {
            if (_isJourneyActive.value && prevValid != null) {
                val stepMeters = prevValid.distanceTo(location)
                if (stepMeters in 2.0f..500.0f) {
                    _distanceTravelled.value += (stepMeters / 1000.0)
                }
            }
            previousValidLocation = location
        }

        updateRemainingRoadDistance(location)

        val statusLabel = when {
            !_isLocationServicesEnabled.value -> "Waiting for GPS"
            _currentLocation.value == null -> "Waiting for GPS"
            !isFixFresh -> "Weak GPS signal"
            !_hasPreciseLocationPermission.value -> "Weak GPS signal"
            acc == null -> "Good GPS signal"
            acc <= goodThreshold -> "Good GPS signal"
            acc <= moderateThreshold -> "Moderate GPS signal"
            else -> "Weak GPS signal"
        }
        _gpsAccuracyStatusLabel.value = statusLabel
        _isGpsSignalWeakWarning.value = statusLabel == "Weak GPS signal" || !isFixFresh || (acc != null && acc > moderateThreshold)

        _gpsStatusText.value = when {
            !_isLocationServicesEnabled.value -> "Location Services Disabled"
            !isFixFresh -> "Stale GPS Location (Weak GPS signal)"
            acc == null -> statusLabel
            else -> "$statusLabel (±${acc.toInt()}m)"
        }

        _navigationTrackingStatusText.value = when {
            !_isJourneyActive.value -> "GPS Ready (Journey Inactive)"
            !_isLocationServicesEnabled.value -> "Paused (GPS Disabled)"
            !isFixFresh -> "Paused (Stale GPS Fix)"
            acc != null && acc > moderateThreshold -> "Weak GPS Signal (±${acc.toInt()}m)"
            _isLocationOnlyMode.value -> "Active (GPS-Only Tracking)"
            _routePoints.value.size >= 2 -> "Active (Following Road Route)"
            else -> "Active"
        }

        // Evaluate Emergency Braking / Sudden Deceleration from >= 60 km/h (completely separate from stationary & off-route)
        processBrakingTelemetrySample(location, fixTime)

        // Overspeed warning check (only when speed reading is reliable)
        val isNowOverspeed = reliable && speedKmh > _overspeedThresholdKmh.value
        _isOverspeedWarning.value = isNowOverspeed
        if (isNowOverspeed) {
            if (nowMs - lastOverspeedAlertTime > 30_000L) {
                lastOverspeedAlertTime = nowMs
                speakManeuver("Warning: Speed exceeds ${_overspeedThresholdKmh.value.toInt()} kilometers per hour.")
            }
        }

        // Update Journey Speed Statistics (Max & Average) & Journey Elapsed Duration
        if (_isJourneyActive.value) {
            if (journeyStartTime > 0L) {
                _journeyTimeSeconds.value = ((nowMs - journeyStartTime) / 1000L).coerceAtLeast(0L)
            }
            if (reliable) {
                if (speedKmh > _maxSpeed.value) {
                    _maxSpeed.value = speedKmh
                }
                speedSamplesSum += speedKmh.toDouble()
                speedSamplesCount += 1
                _averageSpeed.value = (speedSamplesSum / speedSamplesCount).toFloat()
            }
        }

        // Independent Safety & Turn-by-Turn Voice Evaluations during Active Journey:
        // 1. Off-Route Deviation Check
        // 2. Stationary Safety Check (ONLY when explicitly enabled by user; disabled by default)
        // 3. Turn-by-Turn Voice Navigation Guidance
        if (_isJourneyActive.value) {
            evaluateLocationForDeviation(location, fixTime)
            evaluateLocationForStationarySafety(location, speedKmh, fixTime)

            val voiceEval = voiceNavigator.evaluateLocationUpdate(
                location = location,
                destinationPoint = _destinationGeoPoint.value,
                isLocationServicesEnabled = _isLocationServicesEnabled.value,
                nowMs = nowMs
            )
            _activeManeuverStepIndex.value = voiceEval.activeStepIndex
            _distanceToNextManeuverMeters.value = voiceEval.distanceToActiveManeuverMeters
            _voiceGuidanceStatusText.value = when {
                !_isVoiceGuidanceEnabled.value -> "Voice guidance OFF"
                _isVoiceMuted.value -> "Voice guidance Muted"
                else -> voiceEval.guidanceStatusText
            }
            if (voiceEval.bannerPrimaryText.isNotBlank()) {
                _routeStepText.value = voiceEval.bannerPrimaryText
            }
            if (voiceEval.bannerSubtext.isNotBlank()) {
                _routeStepSubtext.value = voiceEval.bannerSubtext
            }
            if (voiceEval.spokenInstruction != null) {
                speakManeuver(voiceEval.spokenInstruction)
            }
            if (voiceEval.stage == ManeuverAnnouncementStage.ARRIVED) {
                reachedDestination()
                return
            }
        }

        // Check if destination is reached (only with accurate & fresh GPS fix within arrival tolerance)
        if (_isJourneyActive.value && _destinationGeoPoint.value != null && isFixAccurate && isFixFresh) {
            val dest = _destinationGeoPoint.value!!
            val destLoc = Location("").apply {
                latitude = dest.latitude
                longitude = dest.longitude
            }
            val straightDistMeters = location.distanceTo(destLoc).toDouble()
            if (straightDistMeters <= TurnByTurnVoiceNavigator.DESTINATION_ARRIVAL_TOLERANCE_METERS) {
                if (!voiceNavigator.hasAnnouncedArrival()) {
                    speakManeuver("You have arrived at your destination.")
                }
                reachedDestination()
            }
        }
    }
    
    fun startFallDetectionService() {
        try {
            val intent = Intent(getApplication(), FallDetectionService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(getApplication(), intent)
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "Failed to start fall detection service", e)
        }
    }

    fun stopFallDetectionService() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_STOP_SERVICE
        }
        getApplication<Application>().startService(intent)
    }

    fun triggerFallDetected() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_TRIGGER_SOS
        }
        getApplication<Application>().startService(intent)
    }

    fun triggerCrashDetected() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_TRIGGER_CRASH
        }
        getApplication<Application>().startService(intent)
    }

    fun triggerManualSOS() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_TRIGGER_SOS
        }
        getApplication<Application>().startService(intent)
    }

    fun cancelCountdown() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_CANCEL_ALERT
        }
        getApplication<Application>().startService(intent)
    }

    fun cancelSOS() {
        val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
            action = FallDetectionService.ACTION_CANCEL_ALERT
        }
        getApplication<Application>().startService(intent)
        
        viewModelScope.launch {
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "SOS Cancelled",
                description = "User manually cancelled SOS."
            )
            historyDao.insertHistory(alert)
        }
    }

    fun toggleSiren() {
        try {
            val intent = Intent(getApplication(), FallDetectionService::class.java).apply {
                action = FallDetectionService.ACTION_TOGGLE_SIREN
            }
            getApplication<Application>().startService(intent)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to toggle siren", e)
        }
    }

    fun setOverspeedThreshold(thresholdKmh: Float) {
        val clamped = thresholdKmh.coerceIn(20f, 200f)
        _overspeedThresholdKmh.value = clamped
        val prefs = getApplication<Application>().getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE)
        prefs.edit().putFloat("pref_overspeed_threshold_kmh", clamped).apply()
        _isOverspeedWarning.value = _isSpeedReliable.value && _currentSpeed.value > clamped
    }

    private var isFlashlightOn = false

    private fun turnOnFlashlight() {
        try {
            val cameraManager = getApplication<Application>().getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            cameraManager.setTorchMode(cameraId, true)
            isFlashlightOn = true
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error turning on flashlight", e)
        }
    }

    private fun turnOffFlashlight() {
        try {
            val cameraManager = getApplication<Application>().getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            cameraManager.setTorchMode(cameraId, false)
            isFlashlightOn = false
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error turning off flashlight", e)
        }
    }

    fun toggleFlashlight() {
        if (isFlashlightOn) {
            turnOffFlashlight()
        } else {
            turnOnFlashlight()
        }
    }

    @Suppress("DEPRECATION")
    private fun sendSmsToContacts(reason: String) {
        viewModelScope.launch {
            try {
                if (androidx.core.app.ActivityCompat.checkSelfPermission(
                        getApplication(), android.Manifest.permission.ACCESS_FINE_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    fusedLocationClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, null
                    ).addOnSuccessListener { location ->
                        if (location != null) {
                            _currentLocation.value = location
                            updateLiveLocationInFirestore(location)
                        }
                        sendSmsWithLocation(reason)
                    }.addOnFailureListener {
                        sendSmsWithLocation(reason)
                    }
                } else {
                    sendSmsWithLocation(reason)
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to fetch location", e)
                sendSmsWithLocation(reason)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun sendSmsWithLocation(reason: String) {
        val currentLoc = _currentLocation.value
        val mapsLink = if (currentLoc != null) {
            "https://google.com/maps?q=${currentLoc.latitude},${currentLoc.longitude}"
        } else {
            "Location unavailable"
        }
        
        val message = if (reason == "Fall Detected") {
            "SHADOWSHIELD ALERT: A fall/impact was detected and the user is unresponsive. Track live location: $mapsLink"
        } else {
            "SHADOWSHIELD ALERT: I need help. Track my continuous live location here: $mapsLink"
        }

        viewModelScope.launch {
            val contactList = contactsDao.getAllContacts().first()
            if (contactList.isEmpty()) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(getApplication(), "No emergency contacts saved! Add contacts to send SMS.", android.widget.Toast.LENGTH_LONG).show()
                }
                return@launch
            }

            val hasSmsPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                getApplication(), android.Manifest.permission.SEND_SMS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (!hasSmsPerm) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(getApplication(), "SMS permission is not granted. Cannot send SMS automatically.", android.widget.Toast.LENGTH_LONG).show()
                }
                return@launch
            }

            var sentCount = 0
            for (contact in contactList) {
                try {
                    val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        getApplication<Application>().getSystemService(android.telephony.SmsManager::class.java)
                    } else {
                        android.telephony.SmsManager.getDefault()
                    }
                    if (smsManager != null) {
                        smsManager.sendTextMessage(contact.phoneNumber, null, message, null, null)
                        sentCount++
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Error sending SMS to ${contact.phoneNumber}", e)
                }
            }

            val statusMsg = if (sentCount > 0) {
                "Queued location SMS to $sentCount emergency contact(s)."
            } else {
                "Failed to dispatch SMS. Check cellular network and permissions."
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(getApplication(), statusMsg, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    fun shareLocationWithContacts(reason: String = "") {
        startLocationUpdates()
        sendSmsToContacts(reason)
    }

    private fun callPriorityContact() {
        viewModelScope.launch {
            val contactList = contactsDao.getAllContacts().first()
            if (contactList.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_CALL)
                intent.data = Uri.parse("tel:${contactList[0].phoneNumber}")
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                try {
                    getApplication<Application>().startActivity(intent)
                } catch (e: SecurityException) {
                    Log.e("MainViewModel", "Call permission denied", e)
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Error making call", e)
                }
            }
        }
    }

    private suspend fun uploadAlertToFirebase(alert: AlertHistory) {
        if (auth.currentUser != null) {
            try {
                firestore.collection("users").document(auth.currentUser!!.uid)
                    .collection("alerts").add(alert).await()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error uploading alert", e)
            }
        }
    }

    private fun updateLiveLocationInFirestore(location: Location) {
        val userId = auth.currentUser?.uid ?: return
        val liveLocationData = mapOf(
            "latitude" to location.latitude,
            "longitude" to location.longitude,
            "timestamp" to System.currentTimeMillis()
        )
        try {
            firestore.collection("users").document(userId)
                .collection("live_location").document("current")
                .set(liveLocationData)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error updating live location in Firestore", e)
        }
    }

    fun checkLocationServicesEnabled(): Boolean {
        return try {
            val lm = getApplication<Application>().getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            val gpsEnabled = lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
            val netEnabled = lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            val enabled = gpsEnabled || netEnabled
            _isLocationServicesEnabled.value = enabled
            if (!enabled) {
                _gpsStatusText.value = "Location Services Disabled"
                _isSpeedReliable.value = false
                _currentSpeed.value = 0f
            }
            enabled
        } catch (e: Exception) {
            _isLocationServicesEnabled.value = false
            false
        }
    }

    /**
     * Pure helper for calculating smoothed ground speed in km/h from a new Location fix
     * and optional previous Location fix. Filters noisy upward GPS jumps, rejects poor accuracy (>40m),
     * preserves responsive braking drops so real deceleration is never hidden, and clamps stationary drift (<1.2 km/h) to 0.0 km/h.
     */
    internal fun computeFilteredSpeedKmh(
        current: Location,
        previous: Location?,
        previousSmoothedKmh: Float
    ): Pair<Float, Boolean> {
        val hasGoodAccuracy = !current.hasAccuracy() || (current.accuracy > 0f && current.accuracy <= 40f)
        if (!hasGoodAccuracy) {
            return Pair(0f, false)
        }

        var rawSpeedMps = -1f
        if (current.hasSpeed() && current.speed >= 0f) {
            rawSpeedMps = current.speed
        } else if (previous != null) {
            val timeDeltaMs = current.time - previous.time
            if (timeDeltaMs in 500L..15000L) {
                val distMeters = current.distanceTo(previous)
                val minMoveThreshold = max(2.5f, (current.accuracy + previous.accuracy) * 0.25f)
                rawSpeedMps = if (distMeters >= minMoveThreshold) {
                    distMeters / (timeDeltaMs / 1000f)
                } else {
                    0f
                }
            }
        }

        if (rawSpeedMps < 0f || rawSpeedMps.isNaN() || rawSpeedMps.isInfinite()) {
            return Pair(0f, false)
        }

        val rawKmh = (rawSpeedMps * 3.6f).coerceIn(0f, 250f)
        // Reject sudden unrealistic upward single-sample spikes (> 90 km/h jump upward in < 3s)
        // Do NOT suppress downward drops so real braking is reflected immediately.
        val filteredKmh = if (previous != null && (current.time - previous.time) < 3000L && (rawKmh - previousSmoothedKmh) > 90f) {
            previousSmoothedKmh
        } else if (rawKmh < previousSmoothedKmh && (previousSmoothedKmh - rawKmh) >= 12f) {
            // Fast response during deceleration so real vehicle braking is never masked
            val brakingAlpha = 0.85f
            brakingAlpha * rawKmh + (1f - brakingAlpha) * previousSmoothedKmh
        } else {
            val alpha = 0.45f
            if (previousSmoothedKmh == 0f) rawKmh else (alpha * rawKmh + (1f - alpha) * previousSmoothedKmh)
        }

        val finalKmh = if (filteredKmh < 1.2f) 0f else filteredKmh
        return Pair(finalKmh, true)
    }

    fun startLocationUpdates(highFrequencyForActiveJourney: Boolean = _isJourneyActive.value) {
        startOrientationSensorTracking()
        val intervalMs = if (highFrequencyForActiveJourney) {
            ACTIVE_NAVIGATION_LOCATION_INTERVAL_MS
        } else {
            IDLE_LOCATION_INTERVAL_MS
        }
        val minIntervalMs = if (highFrequencyForActiveJourney) {
            ACTIVE_NAVIGATION_MIN_UPDATE_INTERVAL_MS
        } else {
            IDLE_MIN_UPDATE_INTERVAL_MS
        }
        _activeLocationIntervalMs.value = intervalMs

        if (!checkLocationServicesEnabled()) {
            _gpsAccuracyStatusLabel.value = "Waiting for GPS"
            return
        }

        val hasFine = androidx.core.app.ActivityCompat.checkSelfPermission(
            getApplication(), android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasCoarse = androidx.core.app.ActivityCompat.checkSelfPermission(
            getApplication(), android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        _hasPreciseLocationPermission.value = hasFine

        if (!hasFine && !hasCoarse) {
            _gpsAccuracyStatusLabel.value = "Waiting for GPS"
            _gpsStatusText.value = "Location Permission Required"
            _isSpeedReliable.value = false
            return
        }

        // Remove any existing callback before registering a fresh one to prevent duplicate listeners
        stopLocationUpdates()
        _activeLocationIntervalMs.value = intervalMs
        startOrientationSensorTracking()

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(minIntervalMs)
            .setWaitForAccurateLocation(false)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    val nowMs = System.currentTimeMillis()
                    updateGpsNavigationFix(location, nowMs)

                    // Reset stale speed timer (if no GPS fix arrives for 6 seconds, decay speed to 0)
                    staleSpeedCheckJob?.cancel()
                    staleSpeedCheckJob = viewModelScope.launch {
                        kotlinx.coroutines.delay(6000L)
                        _currentSpeed.value = 0f
                        smoothedSpeedKmh = 0f
                        _isOverspeedWarning.value = false
                    }
                }
            }
        }

        try {
            if (_currentLocation.value == null) {
                _gpsAccuracyStatusLabel.value = "Waiting for GPS"
                _gpsStatusText.value = "Waiting for GPS..."
            }
            fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                if (lastLoc != null && _currentLocation.value == null && com.example.utils.GeoUtils.isValidGpsLocation(lastLoc)) {
                    _currentLocation.value = lastLoc
                    _lastReliableLocation.value = lastLoc
                    _locationAccuracy.value = if (lastLoc.hasAccuracy()) lastLoc.accuracy else null
                    if (!hasAutoInitializedOrigin && _originGeoPoint.value == null) {
                        hasAutoInitializedOrigin = true
                        _originGeoPoint.value = GeoPoint(lastLoc.latitude, lastLoc.longitude)
                        if (_origin.value.isBlank()) {
                            _origin.value = "Current GPS (${"%.4f".format(lastLoc.latitude)}, ${"%.4f".format(lastLoc.longitude)})"
                            reverseGeocodeOriginAsync(lastLoc.latitude, lastLoc.longitude)
                        }
                        updateDirectDistance()
                    }
                }
            }
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            _gpsAccuracyStatusLabel.value = "Waiting for GPS"
            _gpsStatusText.value = "Location Permission Denied"
            Log.e("MainViewModel", "Location permission denied", e)
        }
    }

    fun stopLocationUpdates() {
        staleSpeedCheckJob?.cancel()
        staleSpeedCheckJob = null
        stopOrientationSensorTracking()
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }

    // Contact Management
    fun addContact(name: String, phone: String, relation: String, email: String? = null) {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanRelation = relation.trim().ifEmpty { "Emergency Contact" }
        if (cleanName.isEmpty() || cleanPhone.isEmpty()) return

        viewModelScope.launch {
            val existing = contactsDao.getAllContacts().first()
            val isDuplicate = existing.any {
                it.phoneNumber.filter { ch -> ch.isDigit() } == cleanPhone.filter { ch -> ch.isDigit() } &&
                    cleanPhone.filter { ch -> ch.isDigit() }.isNotEmpty()
            }
            if (!isDuplicate) {
                contactsDao.insertContact(
                    EmergencyContact(
                        name = cleanName,
                        phoneNumber = cleanPhone,
                        relationship = cleanRelation,
                        email = email?.trim()?.ifEmpty { null }
                    )
                )
            }
        }
    }

    fun updateContact(contact: EmergencyContact) {
        if (contact.name.isBlank() || contact.phoneNumber.isBlank()) return
        viewModelScope.launch {
            contactsDao.updateContact(
                contact.copy(
                    name = contact.name.trim(),
                    phoneNumber = contact.phoneNumber.trim(),
                    relationship = contact.relationship.trim().ifEmpty { "Emergency Contact" }
                )
            )
        }
    }

    fun deleteContact(contact: EmergencyContact) {
        viewModelScope.launch {
            contactsDao.deleteContact(contact)
        }
    }

        // --- PRODUCTION SAFE WALK NAVIGATION & MONITORING ---
    private var journeyTimerJob: kotlinx.coroutines.Job? = null
    private var locationShareJob: kotlinx.coroutines.Job? = null
    private var lastLocationForMovement: Location? = null
    private var lastMovementTime: Long = 0
    private var journeyStartTime: Long = 0L
    private var deviationWarningCount = 0
    
    private val _routePoints = MutableStateFlow<List<GeoPoint>>(emptyList())
    val routePoints: StateFlow<List<GeoPoint>> = _routePoints

    private val _routeSteps = MutableStateFlow<List<com.example.network.OsrmStep>>(emptyList())
    val routeSteps: StateFlow<List<com.example.network.OsrmStep>> = _routeSteps

    private val _originGeoPoint = MutableStateFlow<GeoPoint?>(null)
    val originGeoPoint: StateFlow<GeoPoint?> = _originGeoPoint
    private val _destinationGeoPoint = MutableStateFlow<GeoPoint?>(null)
    val destinationGeoPoint: StateFlow<GeoPoint?> = _destinationGeoPoint
    
    private val _apiErrorMessage = MutableStateFlow<String?>(null)
    val apiErrorMessage: StateFlow<String?> = _apiErrorMessage

    private val _safetyPois = MutableStateFlow<List<com.example.network.OverpassElement>>(emptyList())
    val safetyPois: StateFlow<List<com.example.network.OverpassElement>> = _safetyPois

    private val _placesSearchResults = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())
    val placesSearchResults: StateFlow<List<com.example.network.NominatimResult>> = _placesSearchResults
    
    private val _nearbyEmergencyPlaces = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())
    val nearbyEmergencyPlaces: StateFlow<List<com.example.network.NominatimResult>> = _nearbyEmergencyPlaces
    

    private val _isFallDetectedDuringJourney = MutableStateFlow(false)
    val isFallDetectedDuringJourney: StateFlow<Boolean> = _isFallDetectedDuringJourney

    private val _originSearchResults = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())
    val originSearchResults: StateFlow<List<com.example.network.NominatimResult>> = _originSearchResults


    private val _travelMode = MutableStateFlow("foot")
    val travelMode: StateFlow<String> = _travelMode
    
    private val _distanceTravelled = MutableStateFlow(0.0)
    val distanceTravelled: StateFlow<Double> = _distanceTravelled
    
    private val _journeyTimeSeconds = MutableStateFlow(0L)
    val journeyTimeSeconds: StateFlow<Long> = _journeyTimeSeconds
    
    private val _isDestinationReached = MutableStateFlow(false)
    val isDestinationReached: StateFlow<Boolean> = _isDestinationReached
    
    private val _totalJourneyDistance = MutableStateFlow(0.0)
    val totalJourneyDistance: StateFlow<Double> = _totalJourneyDistance

    private fun reverseGeocodeOriginAsync(lat: Double, lon: Double) {
        viewModelScope.launch {
            try {
                val res = com.example.network.OsmRetrofitClient.nominatimService.reverseGeocodeNominatim(lat, lon)
                val display = res.displayName.trim()
                if (display.isNotEmpty()) {
                    val shortName = display.split(",").take(2).joinToString(", ").trim()
                    if (shortName.isNotEmpty()) {
                        _origin.value = shortName
                    }
                }
            } catch (e: Exception) {
                Log.d("SafeWalk", "Reverse geocoding unavailable, keeping GPS coordinate label")
            }
        }
    }

    fun useCurrentLocationAsOrigin() {
        val loc = _currentLocation.value
        if (loc == null) {
            _apiErrorMessage.value = "Current GPS location is unavailable. Ensure GPS is enabled and permission is granted."
            return
        }
        _apiErrorMessage.value = null
        _originGeoPoint.value = GeoPoint(loc.latitude, loc.longitude)
        _origin.value = "Current GPS (${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)})"
        _originSearchResults.value = emptyList()
        updateDirectDistance()
        reverseGeocodeOriginAsync(loc.latitude, loc.longitude)
        if (_destinationGeoPoint.value != null) {
            updateRoute()
        }
    }

    internal fun updateDirectDistance() {
        val start = _originGeoPoint.value ?: _currentLocation.value?.let { GeoPoint(it.latitude, it.longitude) }
        val end = _destinationGeoPoint.value
        if (start != null && end != null) {
            val meters = com.example.utils.GeoUtils.distanceBetweenMeters(start, end)
            _directDistanceKm.value = meters / 1000.0
        } else {
            _directDistanceKm.value = 0.0
        }
    }

    fun requestRouteCalculation(originQuery: String = "", destQuery: String = "") {
        viewModelScope.launch {
            _apiErrorMessage.value = null

            // Resolve typed Origin query if _originGeoPoint is not yet set or user typed a new place name
            val cleanOrigin = originQuery.trim()
            if (cleanOrigin.isNotEmpty() && !cleanOrigin.startsWith("Current GPS") &&
                (_originGeoPoint.value == null || cleanOrigin != _origin.value)
            ) {
                val cachedOrigin = _originSearchResults.value.firstOrNull()
                if (cachedOrigin != null) {
                    val latD = cachedOrigin.lat.toDoubleOrNull()
                    val lonD = cachedOrigin.lon.toDoubleOrNull()
                    if (latD != null && lonD != null) {
                        _originGeoPoint.value = GeoPoint(latD, lonD)
                        _origin.value = cachedOrigin.displayName.split(",").first().trim()
                        _originSearchResults.value = emptyList()
                    }
                } else {
                    try {
                        _isSearchingOrigin.value = true
                        val found = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(cleanOrigin, limit = 1)
                        val top = found.firstOrNull()
                        val latD = top?.lat?.toDoubleOrNull()
                        val lonD = top?.lon?.toDoubleOrNull()
                        if (top != null && latD != null && lonD != null) {
                            _originGeoPoint.value = GeoPoint(latD, lonD)
                            _origin.value = top.displayName.split(",").first().trim()
                        }
                    } catch (e: Exception) {
                        Log.w("SafeWalk", "Failed to auto-resolve origin query '$cleanOrigin'", e)
                    } finally {
                        _isSearchingOrigin.value = false
                    }
                }
            }

            // Resolve typed Destination query if _destinationGeoPoint is not yet set or user typed a new place name
            val cleanDest = destQuery.trim()
            if (cleanDest.isNotEmpty() && (_destinationGeoPoint.value == null || cleanDest != _destination.value)) {
                val cachedDest = _placesSearchResults.value.firstOrNull()
                if (cachedDest != null) {
                    val latD = cachedDest.lat.toDoubleOrNull()
                    val lonD = cachedDest.lon.toDoubleOrNull()
                    if (latD != null && lonD != null) {
                        _destinationGeoPoint.value = GeoPoint(latD, lonD)
                        _destination.value = cachedDest.displayName.split(",").first().trim()
                        _placesSearchResults.value = emptyList()
                    }
                } else {
                    try {
                        _isSearchingDest.value = true
                        val found = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(cleanDest, limit = 1)
                        val top = found.firstOrNull()
                        val latD = top?.lat?.toDoubleOrNull()
                        val lonD = top?.lon?.toDoubleOrNull()
                        if (top != null && latD != null && lonD != null) {
                            _destinationGeoPoint.value = GeoPoint(latD, lonD)
                            _destination.value = top.displayName.split(",").first().trim()
                        }
                    } catch (e: Exception) {
                        Log.w("SafeWalk", "Failed to auto-resolve destination query '$cleanDest'", e)
                    } finally {
                        _isSearchingDest.value = false
                    }
                }
            }

            val start = _originGeoPoint.value ?: _currentLocation.value?.let { GeoPoint(it.latitude, it.longitude) }
            val end = _destinationGeoPoint.value
            if (start == null) {
                _apiErrorMessage.value = "Please select a 'From' starting location or wait for a GPS fix."
                return@launch
            }
            if (end == null) {
                _apiErrorMessage.value = "Please search and select a 'To' destination first."
                return@launch
            }
            updateRoute()
        }
    }

    fun searchOriginPlaces(query: String) {
        searchOriginJob?.cancel()
        if (query.trim().length < 3) {
            _originSearchResults.value = emptyList()
            _isSearchingOrigin.value = false
            return
        }
        searchOriginJob = viewModelScope.launch {
            _isSearchingOrigin.value = true
            try {
                _apiErrorMessage.value = null
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query.trim(), limit = 5)
                _originSearchResults.value = results
                if (results.isEmpty()) {
                    _apiErrorMessage.value = "No matching starting places found for \"${query.trim()}\"."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _apiErrorMessage.value = "Place search failed: check internet connection."
                android.util.Log.e("SafeWalk", "Autocomplete API failed", e)
            } finally {
                _isSearchingOrigin.value = false
            }
        }
    }

    fun clearRoute() {
        routeCalcJob?.cancel()
        _isRouteLoading.value = false
        _originGeoPoint.value = null
        _origin.value = ""
        _destinationGeoPoint.value = null
        _destination.value = ""
        _routePoints.value = emptyList()
        _totalJourneyDistance.value = 0.0
        _directDistanceKm.value = 0.0
        _routeDistance.value = ""
        _routeEta.value = ""
        _isRouteEtaValid.value = false
        _lastValidatedImpliedSpeedKmh.value = null
        _lastRequestedRouteUrl.value = ""
        _routeSteps.value = emptyList()
        voiceNavigator.reset()
        _hasManeuverSteps.value = false
        _activeManeuverStepIndex.value = 0
        _routeStepText.value = "Select a destination to calculate road route"
        _routeStepSubtext.value = ""
        _apiErrorMessage.value = null
        _routingProviderStatus.value = "Standby"
        _routingProviderName.value = "Standby"
        _routingProfileUsed.value = "Standby"
        _routeCalculationStatus.value = "Standby"
        resetDeviationState()
    }

    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        val latD = lat.toDoubleOrNull()
        val lonD = lon.toDoubleOrNull()
        if (latD != null && lonD != null) {
            _originGeoPoint.value = org.osmdroid.util.GeoPoint(latD, lonD)
            _origin.value = primaryText.split(",")[0].trim()
            _originSearchResults.value = emptyList()
            updateDirectDistance()
            if (_destinationGeoPoint.value != null) {
                updateRoute()
            }
        }
    }

    fun searchPlaces(query: String) {
        searchDestJob?.cancel()
        if (query.trim().length < 3) {
            _placesSearchResults.value = emptyList()
            _isSearchingDest.value = false
            return
        }
        searchDestJob = viewModelScope.launch {
            _isSearchingDest.value = true
            try {
                _apiErrorMessage.value = null
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query.trim(), limit = 5)
                _placesSearchResults.value = results
                if (results.isEmpty()) {
                    _apiErrorMessage.value = "No matching destinations found for \"${query.trim()}\"."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _apiErrorMessage.value = "Destination search failed: check network."
                android.util.Log.e("SafeWalk", "Autocomplete API failed", e)
            } finally {
                _isSearchingDest.value = false
            }
        }
    }

    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        val latD = lat.toDoubleOrNull()
        val lonD = lon.toDoubleOrNull()
        if (latD != null && lonD != null) {
            _destinationGeoPoint.value = org.osmdroid.util.GeoPoint(latD, lonD)
            _destination.value = primaryText.split(",")[0].trim()
            _placesSearchResults.value = emptyList()
            updateDirectDistance()
            updateRoute()
        }
    }

    fun setTravelMode(mode: String) {
        if (_travelMode.value != mode) {
            _travelMode.value = mode
            if (_destinationGeoPoint.value != null) {
                updateRoute()
            }
        }
    }

    fun retryRouteCalculation() {
        updateRoute()
    }

    private fun calculateRemainingDistance(loc: android.location.Location, points: List<org.osmdroid.util.GeoPoint>): Double {
        if (points.isEmpty()) return 0.0
        var minDist = Double.MAX_VALUE
        for (i in 0 until points.size - 1) {
            val dist = com.example.utils.GeoUtils.distanceToLine(org.osmdroid.util.GeoPoint(loc.latitude, loc.longitude), points[i], points[i+1])
            if (dist < minDist) minDist = dist
        }
        return minDist / 1000.0
    }

    fun isMapsApiKeyConfigured(): Boolean {
        val key = com.example.BuildConfig.MAPS_API_KEY
        return key.isNotBlank() && key != "YOUR_API_KEY" && key != "DEFAULT_API_KEY" && !key.startsWith("MY_")
    }

    fun setDeviationThresholdMeters(thresholdMeters: Double) {
        val clamped = thresholdMeters.coerceIn(15.0, 500.0)
        _deviationThresholdMeters.value = clamped
    }

    fun setDeviationCooldownMs(cooldownMs: Long) {
        deviationCooldownMs = cooldownMs.coerceAtLeast(0L)
    }

    fun isDeviationMonitoringArmed(): Boolean = !isDeviationIncidentActive

    fun getDeviationAlertCount(): Int = deviationWarningCount

    fun getDeviationSosDispatchCount(): Int = deviationSosDispatchCount

    fun getConsecutiveOffRouteSamples(): Int = consecutiveOffRouteSamples

    internal fun onRouteRecalculationStarted() {
        _isRouteLoading.value = true
        consecutiveOffRouteSamples = 0
        consecutiveOnRouteSamples = 0
    }

    internal fun applyActiveRoutePoints(points: List<GeoPoint>) {
        routeCalcJob?.cancel()
        _routePoints.value = points
        _isRouteLoading.value = false
        consecutiveOffRouteSamples = 0
        consecutiveOnRouteSamples = 0
        if (points.size >= 2 && _totalJourneyDistance.value <= 0.0) {
            val distMeters = com.example.utils.GeoUtils.calculateRemainingRouteDistanceMeters(points.first(), points) ?: 1000.0
            val distKm = (distMeters / 1000.0).coerceAtLeast(0.01)
            _totalJourneyDistance.value = distKm
            if (_routeDistance.value.isBlank() || _routeDistance.value == "Route unavailable") {
                _routeDistance.value = "%.2f km".format(Locale.US, distKm)
            }
        }
        _currentLocation.value?.let { updateRemainingRoadDistance(it) }
    }

    internal fun resetDeviationState() {
        consecutiveOffRouteSamples = 0
        consecutiveOnRouteSamples = 0
        isDeviationIncidentActive = false
        isDeviationIncidentAcknowledged = false
        lastDeviationAlertTimestampMs = 0L
        lastEvaluatedLocationTimeMs = -1L
        lastEvaluatedLat = Double.NaN
        lastEvaluatedLon = Double.NaN
        deviationWarningCount = 0
        currentDeviationIncidentId = ""
        dispatchedDeviationSosIncidentIds.clear()
        deviationSosDispatchCount = 0
        isRouteDeviationWarning.value = false
        _showDeviationWarning.value = false
        _routeDeviationDistanceMeters.value = 0.0
        _routeDeviationStatusText.value = if (_isJourneyActive.value) "On Route (Monitoring active)" else "Standby (Not navigating)"
    }

    private fun logDeviationDecision(
        decision: String,
        location: Location?,
        distanceMeters: Double = Double.NaN
    ) {
        val accStr = if (location?.hasAccuracy() == true) "%.1fm".format(Locale.US, location.accuracy) else "none"
        val distStr = if (!distanceMeters.isNaN() && !distanceMeters.isInfinite()) "%.1fm".format(Locale.US, distanceMeters) else "N/A"
        val routeState = "journey=${_isJourneyActive.value},pts=${_routePoints.value.size},loading=${_isRouteLoading.value}"
        val summary = "decision=$decision | dist=$distStr | acc=$accStr | $routeState | offCnt=$consecutiveOffRouteSamples | onCnt=$consecutiveOnRouteSamples"
        _lastDeviationDecisionLog.value = summary
        Log.d("OffRouteDetector", summary)
    }

    /**
     * Evaluates a GPS location fix against the active route geometry.
     * - Evaluates only when a journey is active, not in location-only mode, GPS services are enabled,
     *   route recalculation is not in progress, and a valid route geometry (>= 2 points) has loaded.
     * - Ignores unreliable GPS fixes (missing accuracy, accuracy > 40m, or <= 0m) and stale fixes (> 30s old or time <= 0).
     * - Suppresses duplicate or stationary GPS samples (same timestamp or < 1.0m displacement).
     * - Requires [CONSECUTIVE_OFF_ROUTE_SAMPLES_REQUIRED] consecutive valid off-route fixes
     *   before confirming an incident and showing the alert once per incident.
     * - Never opens a second alert while [_showDeviationWarning] is already visible or while the
     *   current deviation incident remains active.
     * - Re-arms monitoring only after the user returns within the safe hysteresis distance
     *   ([REARM_DISTANCE_HYSTERESIS_FACTOR] * threshold) for [CONSECUTIVE_ON_ROUTE_SAMPLES_TO_REARM]
     *   consecutive valid GPS fixes, or when a new journey starts.
     */
    internal fun evaluateLocationForDeviation(
        location: Location,
        nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()
    ) {
        if (!_isJourneyActive.value) {
            logDeviationDecision("IGNORED_JOURNEY_INACTIVE", location)
            return
        }
        if (_isLocationOnlyMode.value) {
            logDeviationDecision("IGNORED_LOCATION_ONLY_MODE", location)
            return
        }
        if (!_isLocationServicesEnabled.value) {
            logDeviationDecision("IGNORED_GPS_DISABLED", location)
            return
        }
        if (_isRouteLoading.value) {
            logDeviationDecision("IGNORED_ROUTE_LOADING", location)
            return
        }

        val activeRoute = _routePoints.value
        if (activeRoute.size < 2) {
            logDeviationDecision("IGNORED_NO_VALID_ROUTE", location)
            return
        }

        if (!location.hasAccuracy() || location.accuracy <= 0f || location.accuracy > MAX_ACCEPTABLE_GPS_ACCURACY_METERS) {
            _routeDeviationStatusText.value = "GPS accuracy weak — off-route check paused"
            logDeviationDecision("IGNORED_INACCURATE_GPS", location)
            return
        }

        if (location.time <= 0L || (nowMs > location.time && (nowMs - location.time) > MAX_LOCATION_AGE_MS)) {
            logDeviationDecision("IGNORED_STALE_GPS", location)
            return
        }

        val isSameTimestamp = location.time == lastEvaluatedLocationTimeMs
        val isStationaryOrDuplicateCoords = !lastEvaluatedLat.isNaN() && !lastEvaluatedLon.isNaN() &&
            com.example.utils.GeoUtils.distanceBetweenMeters(
                GeoPoint(lastEvaluatedLat, lastEvaluatedLon),
                GeoPoint(location.latitude, location.longitude)
            ) < 1.0
        if (isSameTimestamp || isStationaryOrDuplicateCoords) {
            logDeviationDecision("IGNORED_DUPLICATE_SAMPLE", location)
            return
        }
        lastEvaluatedLocationTimeMs = location.time
        lastEvaluatedLat = location.latitude
        lastEvaluatedLon = location.longitude

        val currentGeoPoint = GeoPoint(location.latitude, location.longitude)
        val distanceToRouteMeters = com.example.utils.GeoUtils.minDistanceToPathMeters(currentGeoPoint, activeRoute)
        _routeDeviationDistanceMeters.value = distanceToRouteMeters
        updateRemainingRoadDistance(location)

        val thresholdMeters = _deviationThresholdMeters.value
        val rearmSafeDistanceMeters = thresholdMeters * REARM_DISTANCE_HYSTERESIS_FACTOR

        if (distanceToRouteMeters > thresholdMeters) {
            consecutiveOffRouteSamples++
            consecutiveOnRouteSamples = 0

            if (consecutiveOffRouteSamples >= CONSECUTIVE_OFF_ROUTE_SAMPLES_REQUIRED) {
                if (!isDeviationIncidentActive && !_showDeviationWarning.value) {
                    val cooldownElapsed = lastDeviationAlertTimestampMs == 0L ||
                        (nowMs - lastDeviationAlertTimestampMs) >= deviationCooldownMs
                    if (cooldownElapsed) {
                        isDeviationIncidentActive = true
                        isDeviationIncidentAcknowledged = false
                        isRouteDeviationWarning.value = true
                        _showDeviationWarning.value = true
                        _safetyLevel.value = "Deviation Detected"
                        lastDeviationAlertTimestampMs = nowMs
                        deviationWarningCount++
                        currentDeviationIncidentId = "offroute_${nowMs}_$deviationWarningCount"
                        _routeDeviationStatusText.value = "Off-Route Alert (${distanceToRouteMeters.toInt()}m from route)"
                        logDeviationDecision("ALERT_TRIGGERED", location, distanceToRouteMeters)
                    } else {
                        logDeviationDecision("SUPPRESSED_COOLDOWN", location, distanceToRouteMeters)
                    }
                } else {
                    _routeDeviationStatusText.value = if (isDeviationIncidentAcknowledged) {
                        "Off-route acknowledged (${distanceToRouteMeters.toInt()}m from route)"
                    } else {
                        "Off-Route Alert Active (${distanceToRouteMeters.toInt()}m from route)"
                    }
                    logDeviationDecision("SUPPRESSED_SAME_INCIDENT", location, distanceToRouteMeters)
                }
            } else {
                _routeDeviationStatusText.value = "Checking route deviation ($consecutiveOffRouteSamples/$CONSECUTIVE_OFF_ROUTE_SAMPLES_REQUIRED, ${distanceToRouteMeters.toInt()}m)"
                logDeviationDecision("OFF_ROUTE_PENDING", location, distanceToRouteMeters)
            }
        } else if (distanceToRouteMeters <= rearmSafeDistanceMeters) {
            consecutiveOffRouteSamples = 0
            consecutiveOnRouteSamples++

            if (consecutiveOnRouteSamples >= CONSECUTIVE_ON_ROUTE_SAMPLES_TO_REARM) {
                isDeviationIncidentActive = false
                isDeviationIncidentAcknowledged = false
                isRouteDeviationWarning.value = false
                _showDeviationWarning.value = false
                if (_safetyLevel.value == "Deviation Detected") {
                    _safetyLevel.value = "High"
                }
                _routeDeviationStatusText.value = "On Route (${distanceToRouteMeters.toInt()}m from centerline)"
                logDeviationDecision("ON_ROUTE_REARMED", location, distanceToRouteMeters)
            } else {
                _routeDeviationStatusText.value = if (isDeviationIncidentActive) {
                    "Recovering route ($consecutiveOnRouteSamples/$CONSECUTIVE_ON_ROUTE_SAMPLES_TO_REARM, ${distanceToRouteMeters.toInt()}m)"
                } else {
                    "On Route (${distanceToRouteMeters.toInt()}m from centerline)"
                }
                logDeviationDecision("ON_ROUTE_RECOVERY_PENDING", location, distanceToRouteMeters)
            }
        } else {
            // Within hysteresis deadband (rearmSafeDistanceMeters < distance <= thresholdMeters)
            consecutiveOffRouteSamples = 0
            consecutiveOnRouteSamples = 0
            _routeDeviationStatusText.value = if (isDeviationIncidentActive) {
                "Near route boundary (${distanceToRouteMeters.toInt()}m)"
            } else {
                "On Route (${distanceToRouteMeters.toInt()}m)"
            }
            logDeviationDecision("HYSTERESIS_DEADBAND", location, distanceToRouteMeters)
        }
    }

    fun recalculateRouteFromCurrentLocation() {
        val currentLoc = _currentLocation.value
        if (currentLoc != null) {
            _originGeoPoint.value = GeoPoint(currentLoc.latitude, currentLoc.longitude)
            updateDirectDistance()
        }
        updateRoute()
    }

    /**
     * Builds the ordered list of verified routing endpoint candidates for the given [travelMode].
     * - WALKING ("foot"): Uses ONLY genuine walking profile endpoints (https://routing.openstreetmap.de/routed-foot/route/v1/foot/).
     *   NEVER uses the car-only demo server (router.project-osrm.org) or any driving profile.
     * - DRIVING ("driving"): Uses genuine driving profile endpoints (https://routing.openstreetmap.de/routed-car/route/v1/driving/)
     *   with fallback ONLY to verified driving provider (https://router.project-osrm.org/route/v1/driving/).
     */
    internal fun buildOsrmEndpointCandidates(
        travelMode: String,
        start: GeoPoint,
        end: GeoPoint
    ): List<RoutingEndpointCandidate> {
        val coordPair = "${start.longitude},${start.latitude};${end.longitude},${end.latitude}"
        val queryParams = "?overview=full&geometries=geojson&steps=true"
        return when (travelMode) {
            "driving" -> listOf(
                RoutingEndpointCandidate(
                    providerName = "OSM Germany OSRM",
                    profileUsed = "routed-car / driving",
                    travelMode = "driving",
                    url = "${OSM_DE_DRIVING_BASE_URL}${coordPair}${queryParams}"
                ),
                RoutingEndpointCandidate(
                    providerName = "Project OSRM (Driving Fallback)",
                    profileUsed = "osrm-car / driving",
                    travelMode = "driving",
                    url = "${PROJECT_OSRM_DRIVING_BASE_URL}${coordPair}${queryParams}"
                )
            )
            else -> listOf(
                RoutingEndpointCandidate(
                    providerName = "OSM Germany OSRM",
                    profileUsed = "routed-foot / foot",
                    travelMode = "foot",
                    url = "${OSM_DE_WALKING_BASE_URL}${coordPair}${queryParams}"
                )
            )
        }
    }

    /**
     * Strictly validates a routing response against all 8 integrity & travel-mode plausibility rules:
     * 1. HTTP status is successful (200..299).
     * 2. OSRM response code is "Ok".
     * 3. At least one valid route is returned.
     * 4. Route geometry contains valid coordinates (>= 2 decoded points with finite lat/lon).
     * 5. Route distance is finite and > 0.
     * 6. Route duration is finite and > 0.
     * 7. Response corresponds to the requested travel mode and provider (rejects car endpoints/profiles for walking and vice versa).
     * 8. Response origin and destination correspond to requested coordinates within acceptable snapping tolerance.
     *
     * Computes implied speed `impliedSpeedKmh = (distanceMeters / durationSeconds) * 3.6` ONLY for validation:
     * - For walking ("foot"): plausible speed is [MIN_PLAUSIBLE_WALKING_SPEED_KMH]..[MAX_PLAUSIBLE_WALKING_SPEED_KMH] (1.0..9.5 km/h).
     * - For driving ("driving"): plausible speed is [MIN_PLAUSIBLE_DRIVING_SPEED_KMH]..[MAX_PLAUSIBLE_DRIVING_SPEED_KMH] (3.0..160.0 km/h).
     * - If duration is invalid or implied speed is physically implausible for the selected travel mode:
     *   - Rejects the ETA and sets `"Walking ETA unavailable — routing response failed validation."` (or driving equivalent).
     *   - Keeps the road distance ONLY if route geometry and distance are valid.
     *   - Shows the actual provider and profile used.
     *   - Exposes a retry message in [_apiErrorMessage].
     *   - NEVER manufactures a replacement duration from a hardcoded speed.
     */
    internal fun validateAndApplyOsrmRoute(
        response: com.example.network.OsrmResult?,
        start: GeoPoint,
        end: GeoPoint,
        requestedTravelMode: String = _travelMode.value,
        providerName: String = if (requestedTravelMode == "driving") "OSM Germany OSRM" else "OSM Germany OSRM",
        profileUsed: String = if (requestedTravelMode == "driving") "routed-car / driving" else "routed-foot / foot",
        responseTravelMode: String = requestedTravelMode,
        requestUrl: String = "",
        httpStatusCode: Int = 200,
        enforceEndpointSnapCheck: Boolean = true
    ): RouteValidationResult {
        _originGeoPoint.value = start
        _destinationGeoPoint.value = end
        if (requestUrl.isNotBlank()) {
            _lastRequestedRouteUrl.value = requestUrl
        }
        updateDirectDistance()

        // 1. Validate HTTP status
        if (httpStatusCode !in 200..299 || response == null) {
            val err = "Route unavailable: routing provider returned HTTP $httpStatusCode."
            markRouteUnavailable(err)
            return RouteValidationResult(
                isGeometryAndDistanceValid = false,
                isEtaValid = false,
                roadDistanceKm = 0.0,
                durationSeconds = null,
                impliedSpeedKmh = null,
                formattedDistance = "Route unavailable",
                formattedEta = "",
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = "Route unavailable (HTTP $httpStatusCode)",
                errorMessage = err
            )
        }

        // 7. Validate that response provider/profile/URL matches requested travel mode
        val isModeMismatch = responseTravelMode != requestedTravelMode ||
            (requestedTravelMode == "foot" && (
                profileUsed.contains("driving", ignoreCase = true) ||
                    profileUsed.contains("routed-car", ignoreCase = true) ||
                    profileUsed.contains("osrm-car", ignoreCase = true) ||
                    requestUrl.contains("router.project-osrm.org", ignoreCase = true) ||
                    requestUrl.contains("/driving/", ignoreCase = true) ||
                    requestUrl.contains("routed-car", ignoreCase = true)
                )) ||
            (requestedTravelMode == "driving" && (
                profileUsed.contains("foot", ignoreCase = true) ||
                    requestUrl.contains("/foot/", ignoreCase = true) ||
                    requestUrl.contains("routed-foot", ignoreCase = true)
                ))

        if (isModeMismatch) {
            val err = "Route unavailable: provider profile ($profileUsed) does not match requested travel mode ($requestedTravelMode)."
            markRouteUnavailable(err)
            return RouteValidationResult(
                isGeometryAndDistanceValid = false,
                isEtaValid = false,
                roadDistanceKm = 0.0,
                durationSeconds = null,
                impliedSpeedKmh = null,
                formattedDistance = "Route unavailable",
                formattedEta = "",
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = "Rejected (Travel Mode Profile Mismatch)",
                errorMessage = err
            )
        }

        // 2 & 3. Validate OSRM response code == "Ok" and at least one route
        if (response.code != "Ok" || response.routes.isEmpty()) {
            val err = "Route unavailable: no road route found between selected points."
            markRouteUnavailable(err)
            return RouteValidationResult(
                isGeometryAndDistanceValid = false,
                isEtaValid = false,
                roadDistanceKm = 0.0,
                durationSeconds = null,
                impliedSpeedKmh = null,
                formattedDistance = "Route unavailable",
                formattedEta = "",
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = "Route unavailable",
                errorMessage = err
            )
        }

        val route = response.routes.first()

        // 5. Validate route distance is finite and > 0, and geometry string is non-empty
        if (!route.distance.isFinite() || route.distance <= 0.0 || route.geometry.isBlank()) {
            val err = "Route unavailable: routing response contained invalid distance or empty geometry."
            markRouteUnavailable(err)
            return RouteValidationResult(
                isGeometryAndDistanceValid = false,
                isEtaValid = false,
                roadDistanceKm = 0.0,
                durationSeconds = null,
                impliedSpeedKmh = null,
                formattedDistance = "Route unavailable",
                formattedEta = "",
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = "Route unavailable (Invalid Distance/Geometry)",
                errorMessage = err
            )
        }

        // 4. Decode and validate route geometry coordinates
        val decodedPoints = com.example.utils.PolylineDecoder.decode(route.geometry)
        val hasValidCoordinates = decodedPoints.size >= 2 && decodedPoints.all { pt ->
            pt.latitude.isFinite() && pt.longitude.isFinite() &&
                pt.latitude in -90.0..90.0 && pt.longitude in -180.0..180.0
        }
        if (!hasValidCoordinates) {
            val err = "Route unavailable: received incomplete road geometry."
            markRouteUnavailable(err)
            return RouteValidationResult(
                isGeometryAndDistanceValid = false,
                isEtaValid = false,
                roadDistanceKm = 0.0,
                durationSeconds = null,
                impliedSpeedKmh = null,
                formattedDistance = "Route unavailable",
                formattedEta = "",
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = "Route unavailable (Invalid Coordinates)",
                errorMessage = err
            )
        }

        // 8. Validate that response origin and destination correspond to requested coordinates within snapping tolerance
        if (enforceEndpointSnapCheck) {
            val snappedStart = response.waypoints.firstOrNull()?.location?.takeIf { it.size >= 2 }
                ?.let { GeoPoint(it[1], it[0]) }
                ?: decodedPoints.first()
            val snappedEnd = response.waypoints.lastOrNull()?.location?.takeIf { it.size >= 2 }
                ?.let { GeoPoint(it[1], it[0]) }
                ?: decodedPoints.last()

            val startSnapDistMeters = com.example.utils.GeoUtils.distanceBetweenMeters(start, snappedStart)
            val endSnapDistMeters = com.example.utils.GeoUtils.distanceBetweenMeters(end, snappedEnd)
            if (startSnapDistMeters > MAX_ENDPOINT_SNAP_TOLERANCE_METERS || endSnapDistMeters > MAX_ENDPOINT_SNAP_TOLERANCE_METERS) {
                val err = "Route unavailable: routing response endpoints do not match requested origin/destination."
                markRouteUnavailable(err)
                return RouteValidationResult(
                    isGeometryAndDistanceValid = false,
                    isEtaValid = false,
                    roadDistanceKm = 0.0,
                    durationSeconds = null,
                    impliedSpeedKmh = null,
                    formattedDistance = "Route unavailable",
                    formattedEta = "",
                    providerName = providerName,
                    profileUsed = profileUsed,
                    calculationStatus = "Rejected (Endpoint Coordinate Mismatch)",
                    errorMessage = err
                )
            }
        }

        // Geometry and road distance are valid! Apply road geometry and road distance:
        applyActiveRoutePoints(decodedPoints)
        val roadKm = route.distance / 1000.0
        _totalJourneyDistance.value = roadKm
        val formattedDist = "%.2f km".format(Locale.US, roadKm)
        _routeDistance.value = formattedDist

        if (route.legs.isNotEmpty() && route.legs.first().steps.isNotEmpty()) {
            val rawSteps = route.legs.first().steps
            _routeSteps.value = rawSteps
            val parsedManeuvers = TurnByTurnVoiceNavigator.parseOsrmSteps(rawSteps)
            voiceNavigator.loadManeuverSteps(parsedManeuvers)
            _hasManeuverSteps.value = parsedManeuvers.isNotEmpty()
            _activeManeuverStepIndex.value = voiceNavigator.getCurrentStepIndex()
            if (parsedManeuvers.isNotEmpty()) {
                val upcomingStep = parsedManeuvers.getOrNull(voiceNavigator.getCurrentStepIndex()) ?: parsedManeuvers.first()
                _routeStepText.value = upcomingStep.formatBannerHeadline(upcomingStep.stepDistanceMeters.takeIf { it > 0.0 })
                _voiceGuidanceStatusText.value = when {
                    !_isVoiceGuidanceEnabled.value -> "Voice guidance OFF"
                    _isVoiceMuted.value -> "Voice guidance Muted"
                    else -> "Voice guidance ready (${parsedManeuvers.size} steps)"
                }
            } else {
                _routeStepText.value = "Follow highlighted road route (maneuver steps unavailable)"
                _voiceGuidanceStatusText.value = "Turn-by-turn maneuvers unavailable from routing provider"
            }
        } else {
            _routeSteps.value = emptyList()
            voiceNavigator.reset()
            _hasManeuverSteps.value = false
            _activeManeuverStepIndex.value = 0
            _routeStepText.value = "Follow highlighted road route (maneuver steps unavailable)"
            _voiceGuidanceStatusText.value = "Turn-by-turn maneuvers unavailable from routing provider"
        }

        val modeLabel = if (requestedTravelMode == "driving") "Driving" else "Walking"
        _routingProviderName.value = providerName
        _routingProfileUsed.value = profileUsed
        _routingProviderStatus.value = "$providerName ($profileUsed)"
        _routeStepSubtext.value = if (_hasManeuverSteps.value) {
            "$modeLabel road route via $providerName [$profileUsed] • ${voiceNavigator.getManeuverSteps().size} maneuvers"
        } else {
            "$modeLabel road route via $providerName [$profileUsed] • Maneuver steps unavailable"
        }

        // 6 & Plausibility Check: Validate duration is finite, > 0, and implied speed is physically plausible for travel mode
        val isDurationPositiveFinite = route.duration.isFinite() && route.duration > 0.0
        val impliedSpeedKmh = if (isDurationPositiveFinite) {
            (route.distance / route.duration) * 3.6
        } else {
            Double.NaN
        }
        _lastValidatedImpliedSpeedKmh.value = if (impliedSpeedKmh.isFinite()) impliedSpeedKmh else null

        val isSpeedPlausibleForMode = if (!impliedSpeedKmh.isFinite()) {
            false
        } else if (requestedTravelMode == "driving") {
            impliedSpeedKmh in MIN_PLAUSIBLE_DRIVING_SPEED_KMH..MAX_PLAUSIBLE_DRIVING_SPEED_KMH
        } else {
            impliedSpeedKmh in MIN_PLAUSIBLE_WALKING_SPEED_KMH..MAX_PLAUSIBLE_WALKING_SPEED_KMH
        }

        if (!isDurationPositiveFinite || !isSpeedPlausibleForMode) {
            val invalidEtaMessage = if (requestedTravelMode == "driving") {
                DRIVING_ETA_UNAVAILABLE_MESSAGE
            } else {
                WALKING_ETA_UNAVAILABLE_MESSAGE
            }
            _routeEta.value = invalidEtaMessage
            _isRouteEtaValid.value = false
            _routeCalculationStatus.value = "ETA Rejected (Failed $modeLabel Speed Validation)"
            _apiErrorMessage.value = invalidEtaMessage
            return RouteValidationResult(
                isGeometryAndDistanceValid = true,
                isEtaValid = false,
                roadDistanceKm = roadKm,
                durationSeconds = if (isDurationPositiveFinite) route.duration else null,
                impliedSpeedKmh = if (impliedSpeedKmh.isFinite()) impliedSpeedKmh else null,
                formattedDistance = formattedDist,
                formattedEta = invalidEtaMessage,
                providerName = providerName,
                profileUsed = profileUsed,
                calculationStatus = _routeCalculationStatus.value,
                errorMessage = invalidEtaMessage
            )
        }

        // Duration and implied speed passed validation — use the provider's actual returned duration
        val totalMinutes = max(1L, (route.duration / 60.0).roundToLong())
        val formattedEta = if (totalMinutes >= 120L) {
            val hrs = totalMinutes / 60L
            val mins = totalMinutes % 60L
            "$hrs hr $mins min ($totalMinutes mins)"
        } else {
            "$totalMinutes mins"
        }
        _routeEta.value = formattedEta
        _isRouteEtaValid.value = true
        _routeCalculationStatus.value = "Validated ($modeLabel)"
        _apiErrorMessage.value = null

        return RouteValidationResult(
            isGeometryAndDistanceValid = true,
            isEtaValid = true,
            roadDistanceKm = roadKm,
            durationSeconds = route.duration,
            impliedSpeedKmh = impliedSpeedKmh,
            formattedDistance = formattedDist,
            formattedEta = formattedEta,
            providerName = providerName,
            profileUsed = profileUsed,
            calculationStatus = _routeCalculationStatus.value,
            errorMessage = null
        )
    }

    /**
     * Validates and applies an OSRM routing response using [validateAndApplyOsrmRoute].
     */
    internal fun applyOsrmRouteResult(
        response: com.example.network.OsrmResult,
        start: GeoPoint,
        end: GeoPoint,
        requestedTravelMode: String = _travelMode.value,
        providerName: String = if (requestedTravelMode == "driving") "OSM Germany OSRM" else "OSM Germany OSRM",
        profileUsed: String = if (requestedTravelMode == "driving") "routed-car / driving" else "routed-foot / foot",
        responseTravelMode: String = requestedTravelMode,
        requestUrl: String = "",
        httpStatusCode: Int = 200,
        enforceEndpointSnapCheck: Boolean = true
    ): Boolean {
        val result = validateAndApplyOsrmRoute(
            response = response,
            start = start,
            end = end,
            requestedTravelMode = requestedTravelMode,
            providerName = providerName,
            profileUsed = profileUsed,
            responseTravelMode = responseTravelMode,
            requestUrl = requestUrl,
            httpStatusCode = httpStatusCode,
            enforceEndpointSnapCheck = enforceEndpointSnapCheck
        )
        return result.isGeometryAndDistanceValid
    }

    internal fun markRouteUnavailable(errorMessage: String) {
        _routePoints.value = emptyList()
        _totalJourneyDistance.value = 0.0
        _routeDistance.value = "Route unavailable"
        _routeEta.value = ""
        _isRouteEtaValid.value = false
        _lastValidatedImpliedSpeedKmh.value = null
        _routeSteps.value = emptyList()
        voiceNavigator.reset()
        _hasManeuverSteps.value = false
        _activeManeuverStepIndex.value = 0
        _routeStepText.value = "Route unavailable"
        _routeStepSubtext.value = "Retry or switch to location-only tracking"
        _routingProviderStatus.value = "Route unavailable"
        _routingProviderName.value = "Route unavailable"
        _routingProfileUsed.value = "None"
        _routeCalculationStatus.value = "Route unavailable"
        _voiceGuidanceStatusText.value = "Voice guidance standby (no active route)"
        _apiErrorMessage.value = errorMessage
        _isRouteLoading.value = false
    }

    private fun updateRoute() {
        val start = _originGeoPoint.value ?: _currentLocation.value?.let { org.osmdroid.util.GeoPoint(it.latitude, it.longitude) }
        val end = _destinationGeoPoint.value
        if (start == null) {
            _apiErrorMessage.value = "Waiting for starting GPS location (or enter a 'From' location above)."
            return
        }
        if (end == null) return

        updateDirectDistance()
        routeCalcJob?.cancel()
        onRouteRecalculationStarted()
        val requestedMode = _travelMode.value
        _routeCalculationStatus.value = "Calculating (${if (requestedMode == "driving") "Driving" else "Walking"})..."

        routeCalcJob = viewModelScope.launch {
            _apiErrorMessage.value = null
            var fullyValidatedRouteLoaded = false
            var partialValidGeometryResult: RouteValidationResult? = null

            // 1. Try Google Directions API first ONLY if MAPS_API_KEY is configured, validating mode and speed plausibility
            if (isMapsApiKeyConfigured()) {
                try {
                    val gMode = if (requestedMode == "driving") "driving" else "walking"
                    val gResponse = com.example.network.OsmRetrofitClient.googleDirectionsService.getGoogleDirections(
                        origin = "${start.latitude},${start.longitude}",
                        destination = "${end.latitude},${end.longitude}",
                        mode = gMode,
                        apiKey = com.example.BuildConfig.MAPS_API_KEY
                    )
                    if (gResponse.status == "OK" && gResponse.routes.isNotEmpty()) {
                        val gRoute = gResponse.routes.first()
                        val encodedPoints = gRoute.overviewPolyline?.points.orEmpty()
                        val firstLeg = gRoute.legs.firstOrNull()
                        val distMeters = firstLeg?.distance?.value ?: 0.0
                        val durSeconds = firstLeg?.duration?.value ?: 0.0
                        if (encodedPoints.isNotEmpty() && distMeters > 0.0) {
                            val syntheticOsrm = com.example.network.OsrmResult(
                                code = "Ok",
                                routes = listOf(
                                    com.example.network.OsrmRoute(
                                        geometry = encodedPoints,
                                        distance = distMeters,
                                        duration = durSeconds
                                    )
                                )
                            )
                            val validation = validateAndApplyOsrmRoute(
                                response = syntheticOsrm,
                                start = start,
                                end = end,
                                requestedTravelMode = requestedMode,
                                providerName = "Google Directions API",
                                profileUsed = gMode,
                                responseTravelMode = requestedMode,
                                requestUrl = "https://maps.googleapis.com/maps/api/directions/json?mode=$gMode",
                                httpStatusCode = 200
                            )
                            if (validation.isGeometryAndDistanceValid && validation.isEtaValid) {
                                val firstStepHtml = firstLeg?.steps?.firstOrNull()?.htmlInstructions.orEmpty()
                                val cleanInstruction = firstStepHtml.replace(Regex("<[^>]*>"), "").trim()
                                if (cleanInstruction.isNotEmpty()) {
                                    _routeStepText.value = cleanInstruction
                                }
                                fullyValidatedRouteLoaded = true
                            } else if (validation.isGeometryAndDistanceValid) {
                                partialValidGeometryResult = validation
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("SafeWalk", "Google Directions API unavailable, falling back to verified OSRM provider", e)
                }
            }

            // 2. Query verified travel-mode-specific OSRM endpoints (Walking -> routed-foot ONLY; Driving -> routed-car then Project OSRM driving)
            if (!fullyValidatedRouteLoaded) {
                val candidates = buildOsrmEndpointCandidates(requestedMode, start, end)
                for (candidate in candidates) {
                    if (fullyValidatedRouteLoaded) break
                    try {
                        _lastRequestedRouteUrl.value = candidate.url
                        val httpResponse = com.example.network.OsmRetrofitClient.osrmService.getRouteOsrmResponse(candidate.url)
                        val validation = validateAndApplyOsrmRoute(
                            response = httpResponse.body(),
                            start = start,
                            end = end,
                            requestedTravelMode = requestedMode,
                            providerName = candidate.providerName,
                            profileUsed = candidate.profileUsed,
                            responseTravelMode = candidate.travelMode,
                            requestUrl = candidate.url,
                            httpStatusCode = httpResponse.code()
                        )
                        if (validation.isGeometryAndDistanceValid && validation.isEtaValid) {
                            fullyValidatedRouteLoaded = true
                        } else if (validation.isGeometryAndDistanceValid) {
                            partialValidGeometryResult = validation
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("SafeWalk", "OSRM candidate failed (${candidate.providerName} - ${candidate.profileUsed})", e)
                    }
                }
            }

            if (!fullyValidatedRouteLoaded && partialValidGeometryResult == null) {
                markRouteUnavailable("Route unavailable: unable to reach a verified ${if (requestedMode == "driving") "driving" else "walking"} routing provider.")
            }
            _isRouteLoading.value = false
        }
    }

    fun startJourney(dest: String) {
        if (_isJourneyActive.value) return
        journeyStartTime = System.currentTimeMillis()
        _isJourneyActive.value = true
        // Default to Satellite imagery during active Safe Walk navigation
        if (_googleMapTypeMode.value.isBlank()) {
            _googleMapTypeMode.value = "SATELLITE"
        }
        startLocationUpdates(highFrequencyForActiveJourney = true)
        if (!_isOrientationSensorRegistered.value) {
            startOrientationSensorTracking()
        }
        startFallDetectionService()
        _isMapFollowModeEnabled.value = true
        _currentLocation.value?.let {
            _cameraCenterTarget.value = GeoPoint(it.latitude, it.longitude)
        }
        _destination.value = dest
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        _isDestinationReached.value = false
        _distanceTravelled.value = 0.0
        _journeyTimeSeconds.value = 0L
        resetDeviationState()
        resetStationarySafetyState()
        _routeDeviationStatusText.value = if (_isLocationOnlyMode.value) {
            "GPS-Only Mode (Route deviation check off)"
        } else {
            "On Route (Monitoring active)"
        }
        _navigationTrackingStatusText.value = if (_isLocationOnlyMode.value) {
            "Active (GPS-Only Tracking)"
        } else {
            "Active (Following Road Route)"
        }

        // Reset journey speed statistics
        _maxSpeed.value = 0f
        _averageSpeed.value = 0f
        speedSamplesSum = 0.0
        speedSamplesCount = 0

        lastLocationTime = System.currentTimeMillis()
        lastLocationPoint = _currentLocation.value
        
        if (_routePoints.value.isEmpty() && _destinationGeoPoint.value != null && !_isLocationOnlyMode.value) {
            updateRoute()
        } else if (_currentLocation.value != null) {
            updateRemainingRoadDistance(_currentLocation.value!!)
        }

        // Announce start of journey via Turn-by-Turn Voice Navigator
        val startEval = voiceNavigator.onJourneyStarted()
        _activeManeuverStepIndex.value = startEval.activeStepIndex
        _distanceToNextManeuverMeters.value = startEval.distanceToActiveManeuverMeters
        if (startEval.bannerPrimaryText.isNotBlank()) {
            _routeStepText.value = startEval.bannerPrimaryText
        }
        if (startEval.bannerSubtext.isNotBlank()) {
            _routeStepSubtext.value = startEval.bannerSubtext
        }
        _voiceGuidanceStatusText.value = when {
            !_isVoiceGuidanceEnabled.value -> "Voice guidance OFF"
            _isVoiceMuted.value -> "Voice guidance Muted"
            else -> startEval.guidanceStatusText
        }
        if (startEval.spokenInstruction != null) {
            speakManeuver(startEval.spokenInstruction)
        }

        journeyTimerJob?.cancel()
        journeyTimerJob = viewModelScope.launch {
            while (_isJourneyActive.value) {
                kotlinx.coroutines.delay(10000)
                val currentTime = System.currentTimeMillis()
                if (journeyStartTime > 0L) {
                    _journeyTimeSeconds.value = ((currentTime - journeyStartTime) / 1000L).coerceAtLeast(0L)
                }
                val location = _currentLocation.value ?: continue
                
                // Destination Reached check (Stationary Safety Check is evaluated strictly via evaluateLocationForStationarySafety when enabled)
                val end = _destinationGeoPoint.value
                if (end != null && (!location.hasAccuracy() || (location.accuracy > 0f && location.accuracy <= MAX_ACCEPTABLE_GPS_ACCURACY_METERS))) {
                    val endLoc = android.location.Location("").apply { latitude = end.latitude; longitude = end.longitude }
                    if (location.distanceTo(endLoc) <= TurnByTurnVoiceNavigator.DESTINATION_ARRIVAL_TOLERANCE_METERS) {
                        if (!voiceNavigator.hasAnnouncedArrival()) {
                            speakManeuver("You have arrived at your destination.")
                        }
                        reachedDestination()
                    }
                }
            }
        }
    }

    fun endJourneyManual() {
        if (!_isJourneyActive.value) return
        val destLabel = _destination.value.ifEmpty { "Selected Destination" }
        val origLabel = _origin.value.ifEmpty {
            _currentLocation.value?.let { "%.4f, %.4f".format(it.latitude, it.longitude) } ?: "Current GPS"
        }
        val distKm = if (_totalJourneyDistance.value > 0.0) _totalJourneyDistance.value else _distanceTravelled.value
        val avgSpd = _averageSpeed.value
        val maxSpd = _maxSpeed.value
        val provider = _routingProviderStatus.value
        val startedAt = if (journeyStartTime > 0L) journeyStartTime else System.currentTimeMillis()
        val endedAt = System.currentTimeMillis()

        _isJourneyActive.value = false
        _activeLocationIntervalMs.value = IDLE_LOCATION_INTERVAL_MS
        journeyTimerJob?.cancel()
        journeyTimerJob = null
        stopLocationUpdates()
        try {
            tts?.stop()
        } catch (_: Exception) {}
        voiceNavigator.reset()
        _hasManeuverSteps.value = false
        _activeManeuverStepIndex.value = 0
        _distanceToNextManeuverMeters.value = null
        _safetyLevel.value = "Ended Manually"
        _routeDistance.value = ""
        _routeEta.value = ""
        _isRouteEtaValid.value = false
        _routeStepText.value = "Journey ended"
        _routeStepSubtext.value = ""
        _routePoints.value = emptyList()
        _destinationGeoPoint.value = null
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        _isOverspeedWarning.value = false
        resetDeviationState()
        resetStationarySafetyState()
        clearFirebaseSafeWalk()
        viewModelScope.launch {
            journeyDao.insertJourney(
                JourneyRecord(
                    startTime = startedAt,
                    endTime = endedAt,
                    originName = origLabel,
                    destinationName = destLabel,
                    distanceKm = distKm,
                    averageSpeedKmh = avgSpd,
                    maxSpeedKmh = maxSpd,
                    routeProvider = provider,
                    status = "ENDED_MANUALLY"
                )
            )
            val alert = com.example.data.model.AlertHistory(
                timestamp = endedAt,
                type = "Safe Walk Ended",
                description = "Ended monitored journey to $destLabel (${"%.1f".format(distKm)} km, Avg ${"%.1f".format(avgSpd)} km/h, Max ${"%.1f".format(maxSpd)} km/h)."
            )
            historyDao.insertHistory(alert)
        }
    }
    
    private fun reachedDestination() {
        if (!_isJourneyActive.value) return
        val destLabel = _destination.value.ifEmpty { "Selected Destination" }
        val origLabel = _origin.value.ifEmpty {
            _currentLocation.value?.let { "%.4f, %.4f".format(it.latitude, it.longitude) } ?: "Current GPS"
        }
        val distKm = if (_totalJourneyDistance.value > 0.0) _totalJourneyDistance.value else _distanceTravelled.value
        val avgSpd = _averageSpeed.value
        val maxSpd = _maxSpeed.value
        val provider = _routingProviderStatus.value
        val startedAt = if (journeyStartTime > 0L) journeyStartTime else System.currentTimeMillis()
        val endedAt = System.currentTimeMillis()

        _isJourneyActive.value = false
        journeyTimerJob?.cancel()
        journeyTimerJob = null
        stopLocationUpdates()
        _isDestinationReached.value = true
        _safetyLevel.value = "Destination Reached"
        _routeDistance.value = "0.0 km"
        _routeEta.value = "Arrived"
        _routeStepText.value = "You have arrived at your destination."
        _routeStepSubtext.value = "Arrived safely"
        _voiceGuidanceStatusText.value = "Arrived at destination"
        resetDeviationState()
        resetStationarySafetyState()
        clearFirebaseSafeWalk()
        viewModelScope.launch {
            journeyDao.insertJourney(
                JourneyRecord(
                    startTime = startedAt,
                    endTime = endedAt,
                    originName = origLabel,
                    destinationName = destLabel,
                    distanceKm = distKm,
                    averageSpeedKmh = avgSpd,
                    maxSpeedKmh = maxSpd,
                    routeProvider = provider,
                    status = "COMPLETED"
                )
            )
            val alert = com.example.data.model.AlertHistory(
                timestamp = endedAt,
                type = "Safe Walk Completed",
                description = "Arrived safely at $destLabel (${"%.1f".format(distKm)} km, Avg ${"%.1f".format(avgSpd)} km/h)."
            )
            historyDao.insertHistory(alert)
        }
    }

    // --- EMERGENCY BRAKING / SUDDEN DECELERATION SAFETY WORKFLOW ---

    internal fun processBrakingTelemetrySample(
        location: Location,
        nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()
    ): EmergencyBrakingEvent? {
        if (!_emergencyBrakingEnabled.value) return null
        val event = emergencyBrakingDetector.evaluateGpsLocation(location, nowMs)
        if (event != null && _activeBrakingIncident.value == null) {
            startEmergencyBrakingAlert(event, nowMs)
        }
        return event
    }

    internal fun processBrakingTelemetrySample(
        speedKmh: Float,
        isSpeedReliable: Boolean,
        accuracyMeters: Float,
        latitude: Double,
        longitude: Double,
        sampleTimestampMs: Long
    ): EmergencyBrakingEvent? {
        if (!_emergencyBrakingEnabled.value) return null
        val event = emergencyBrakingDetector.processGpsSample(
            speedKmh = speedKmh,
            isSpeedReliable = isSpeedReliable,
            accuracyMeters = accuracyMeters,
            latitude = latitude,
            longitude = longitude,
            sampleTimestampMs = sampleTimestampMs
        )
        if (event != null && _activeBrakingIncident.value == null) {
            startEmergencyBrakingAlert(event, sampleTimestampMs)
        }
        return event
    }

    internal fun startEmergencyBrakingAlert(
        event: EmergencyBrakingEvent,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (_activeBrakingIncident.value != null) return

        val countdownSecs = _emergencyBrakingCountdownSeconds.value.coerceIn(10, 60)
        val incident = EmergencyBrakingIncident(
            incidentId = event.incidentId,
            timestamp = event.timestampMs,
            preBrakingSpeedKmh = event.preBrakingSpeedKmh,
            postBrakingSpeedKmh = event.postBrakingSpeedKmh,
            speedDropKmh = event.speedDropKmh,
            peakDecelerationMps2 = event.peakDecelerationMps2,
            accelerometerPeakG = event.accelerometerPeakG,
            latitude = event.latitude,
            longitude = event.longitude,
            locationAccuracyMeters = event.locationAccuracyMeters,
            locationTimestamp = event.locationTimestampMs,
            isLocationStale = false,
            status = "COUNTDOWN_ACTIVE",
            acknowledgedAt = null,
            sosDispatchedAt = null,
            dispatchSummary = "Countdown active ($countdownSecs sec)"
        )

        _activeBrakingIncident.value = incident
        _brakingAlertRemainingSeconds.value = countdownSecs
        _lastSosDispatchStatus.value = null

        postEmergencyBrakingNotification(incident)

        viewModelScope.launch {
            brakingIncidentDao.insertIncident(incident)
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = event.timestampMs,
                    type = "Emergency Braking Detected",
                    description = "Sudden deceleration from ${"%.1f".format(event.preBrakingSpeedKmh)} km/h to ${"%.1f".format(event.postBrakingSpeedKmh)} km/h (${"%.1f".format(event.decelerationMps2)} m/s²). Awaiting user safety confirmation."
                )
            )
        }

        brakingCountdownJob?.cancel()
        brakingCountdownJob = viewModelScope.launch {
            var remaining = countdownSecs
            while (remaining > 0 && _activeBrakingIncident.value?.incidentId == incident.incidentId &&
                (_activeBrakingIncident.value?.status == "ALERT_ACTIVE" || _activeBrakingIncident.value?.status == "COUNTDOWN_ACTIVE")
            ) {
                kotlinx.coroutines.delay(1000L)
                remaining -= 1
                _brakingAlertRemainingSeconds.value = remaining
            }
            val current = _activeBrakingIncident.value
            if (current != null && current.incidentId == incident.incidentId &&
                (current.status == "ALERT_ACTIVE" || current.status == "COUNTDOWN_ACTIVE") && remaining <= 0
            ) {
                dispatchEmergencyBrakingSosSuspend(incident.incidentId, System.currentTimeMillis())
            }
        }
    }

    fun acknowledgeEmergencyBrakingSafe(nowMs: Long = System.currentTimeMillis()) {
        val current = _activeBrakingIncident.value ?: return
        acknowledgedBrakingIncidentIds.add(current.incidentId)
        brakingCountdownJob?.cancel()
        brakingCountdownJob = null
        cancelEmergencyBrakingNotification()
        emergencyBrakingDetector.onIncidentAcknowledgedOrResolved(nowMs)

        val updated = current.copy(
            status = "ACKNOWLEDGED_SAFE",
            acknowledgedAt = nowMs,
            dispatchSummary = "User tapped I'M SAFE; pending automatic SOS cancelled."
        )
        _activeBrakingIncident.value = null
        _brakingAlertRemainingSeconds.value = 0
        _lastSosDispatchStatus.value = "User confirmed I'M SAFE — pending SOS cancelled"

        viewModelScope.launch {
            brakingIncidentDao.insertIncident(updated)
            brakingIncidentDao.updateIncident(updated)
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = nowMs,
                    type = "Emergency Braking — Safe",
                    description = "User confirmed 'I'M SAFE' after sudden deceleration (${"%.1f".format(current.preBrakingSpeedKmh)} → ${"%.1f".format(current.postBrakingSpeedKmh)} km/h). Automatic SOS was cancelled."
                )
            )
        }
    }

    fun cancelAccidentalEmergencyBraking(nowMs: Long = System.currentTimeMillis()) {
        val current = _activeBrakingIncident.value ?: return
        cancelledBrakingIncidentIds.add(current.incidentId)
        brakingCountdownJob?.cancel()
        brakingCountdownJob = null
        cancelEmergencyBrakingNotification()
        emergencyBrakingDetector.onIncidentAcknowledgedOrResolved(nowMs)

        val updated = current.copy(
            status = "CANCELLED_ACCIDENTAL",
            acknowledgedAt = nowMs,
            dispatchSummary = "Cancelled as accidental alert by user; future monitoring remains active."
        )
        _activeBrakingIncident.value = null
        _brakingAlertRemainingSeconds.value = 0
        _lastSosDispatchStatus.value = "Accidental Alert Cancelled"

        viewModelScope.launch {
            brakingIncidentDao.insertIncident(updated)
            brakingIncidentDao.updateIncident(updated)
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = nowMs,
                    type = "Emergency Braking — Accidental Cancelled",
                    description = "User dismissed emergency braking alert as accidental."
                )
            )
        }
    }

    fun triggerEmergencyBrakingSosNow(nowMs: Long = System.currentTimeMillis()) {
        val current = _activeBrakingIncident.value ?: return
        brakingCountdownJob?.cancel()
        brakingCountdownJob = null
        dispatchEmergencyBrakingSos(current.incidentId, nowMs)
    }

    fun dispatchEmergencyBrakingSos(incidentId: String, nowMs: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            dispatchEmergencyBrakingSosSuspend(incidentId, nowMs)
        }
    }

    fun retryEmergencyBrakingSos(incidentId: String, nowMs: Long = System.currentTimeMillis()) {
        dispatchedBrakingSosIds.remove(incidentId)
        dispatchEmergencyBrakingSos(incidentId, nowMs)
    }

    fun dismissResolvedBrakingIncident() {
        val current = _activeBrakingIncident.value ?: return
        if (current.status != "ALERT_ACTIVE" && current.status != "COUNTDOWN_ACTIVE") {
            cancelEmergencyBrakingNotification()
            emergencyBrakingDetector.onIncidentAcknowledgedOrResolved(System.currentTimeMillis())
            _activeBrakingIncident.value = null
        }
    }

    internal fun formatEmergencyBrakingSosMessage(
        incident: EmergencyBrakingIncident,
        triggerReason: String
    ): String {
        val (msg, _) = formatEmergencyBrakingSosMessage(incident, null, incident.timestamp)
        return "$msg [Trigger: $triggerReason]"
    }

    internal fun formatEmergencyBrakingSosMessage(
        incident: EmergencyBrakingIncident,
        latestLocation: Location?,
        nowMs: Long
    ): Pair<String, Boolean> {
        val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val incidentTimeStr = timeFmt.format(Date(incident.timestamp))
        val speedInfo = "Speed dropped from ${"%.1f".format(incident.preBrakingSpeedKmh)} km/h to ${"%.1f".format(incident.postBrakingSpeedKmh)} km/h (${"%.1f".format(incident.decelerationMps2)} m/s²)"

        val loc = latestLocation
        if (loc == null) {
            return if (incident.latitude != null && incident.longitude != null) {
                val locTimestamp = incident.locationTimestamp
                val locAgeMs = if (locTimestamp != null && nowMs > locTimestamp) {
                    nowMs - locTimestamp
                } else {
                    0L
                }
                val isStale = incident.isLocationStale || locAgeMs > MAX_SOS_FRESH_LOCATION_AGE_MS
                val mapUrl = "https://maps.google.com/?q=${"%.5f".format(Locale.US, incident.latitude)},${"%.5f".format(Locale.US, incident.longitude)}"
                val accStr = incident.locationAccuracyMeters?.let { "±${it.toInt()}m" } ?: "acc unknown"
                val locLabel = if (isStale) {
                    val staleTimeStr = timeFmt.format(Date(locTimestamp ?: incident.timestamp))
                    "Last known stale GPS fix (recorded at $staleTimeStr, $accStr): ${"%.5f".format(Locale.US, incident.latitude)}, ${"%.5f".format(Locale.US, incident.longitude)} $mapUrl"
                } else {
                    "Current GPS fix ($accStr): ${"%.5f".format(Locale.US, incident.latitude)}, ${"%.5f".format(Locale.US, incident.longitude)} $mapUrl"
                }
                Pair(
                    "SHADOWSHIELD EMERGENCY BRAKING SOS [$incidentTimeStr]: Sudden deceleration detected ($speedInfo). No response from user. $locLabel",
                    isStale
                )
            } else {
                Pair(
                    "SHADOWSHIELD EMERGENCY BRAKING SOS [$incidentTimeStr]: Sudden deceleration detected ($speedInfo). No response from user. GPS location unavailable.",
                    true
                )
            }
        }

        val locTime = if (loc.time > 0L) loc.time else nowMs
        val ageMs = (nowMs - locTime).coerceAtLeast(0L)
        val isStale = ageMs > MAX_SOS_FRESH_LOCATION_AGE_MS
        val accStr = if (loc.hasAccuracy()) "±${loc.accuracy.toInt()}m" else "acc unknown"
        val mapUrl = "https://maps.google.com/?q=${"%.5f".format(Locale.US, loc.latitude)},${"%.5f".format(Locale.US, loc.longitude)}"
        val locLabel = if (isStale) {
            val staleTimeStr = timeFmt.format(Date(locTime))
            "Last known stale GPS fix (recorded at $staleTimeStr, $accStr): ${"%.5f".format(Locale.US, loc.latitude)}, ${"%.5f".format(Locale.US, loc.longitude)} $mapUrl"
        } else {
            "Current GPS fix ($accStr): ${"%.5f".format(Locale.US, loc.latitude)}, ${"%.5f".format(Locale.US, loc.longitude)} $mapUrl"
        }

        val fullMsg = "SHADOWSHIELD EMERGENCY BRAKING SOS [$incidentTimeStr]: Sudden deceleration detected ($speedInfo). No response from user. $locLabel"
        return Pair(fullMsg, isStale)
    }

    internal suspend fun dispatchEmergencyBrakingSosSuspend(
        incidentId: String,
        triggerReason: String
    ): EmergencyBrakingIncident {
        val result = dispatchEmergencyBrakingSosSuspend(incidentId, System.currentTimeMillis())
        return result ?: EmergencyBrakingIncident(
            incidentId = incidentId,
            timestamp = System.currentTimeMillis(),
            preBrakingSpeedKmh = 0f,
            postBrakingSpeedKmh = 0f,
            speedDropKmh = 0f,
            peakDecelerationMps2 = 0f,
            accelerometerPeakG = 0f,
            latitude = null,
            longitude = null,
            locationAccuracyMeters = null,
            locationTimestamp = null,
            isLocationStale = true,
            status = "ACKNOWLEDGED_SAFE",
            dispatchSummary = triggerReason
        )
    }

    @Suppress("DEPRECATION")
    internal suspend fun dispatchEmergencyBrakingSosSuspend(
        incidentId: String,
        nowMs: Long = System.currentTimeMillis()
    ): EmergencyBrakingIncident? {
        if (acknowledgedBrakingIncidentIds.contains(incidentId)) {
            val existing = brakingIncidentDao.getIncidentById(incidentId)
            return existing?.copy(status = "ACKNOWLEDGED_SAFE")
                ?: EmergencyBrakingIncident(
                    incidentId = incidentId,
                    timestamp = nowMs,
                    preBrakingSpeedKmh = 0f,
                    postBrakingSpeedKmh = 0f,
                    speedDropKmh = 0f,
                    peakDecelerationMps2 = 0f,
                    accelerometerPeakG = 0f,
                    latitude = null,
                    longitude = null,
                    locationAccuracyMeters = null,
                    locationTimestamp = null,
                    isLocationStale = false,
                    status = "ACKNOWLEDGED_SAFE",
                    acknowledgedAt = nowMs,
                    dispatchSummary = "User tapped I'M SAFE; pending automatic SOS cancelled."
                )
        }
        if (cancelledBrakingIncidentIds.contains(incidentId)) {
            val existing = brakingIncidentDao.getIncidentById(incidentId)
            return existing?.copy(status = "CANCELLED_ACCIDENTAL")
        }

        val baseIncident = _activeBrakingIncident.value?.takeIf { it.incidentId == incidentId }
            ?: brakingIncidentDao.getIncidentById(incidentId)
            ?: return null

        // If already acknowledged safe or cancelled accidental, never dispatch SOS
        if (baseIncident.status == "ACKNOWLEDGED_SAFE" || baseIncident.status == "CANCELLED_ACCIDENTAL") {
            return baseIncident
        }

        // Prevent duplicate SOS dispatch for the same incidentId
        if (dispatchedBrakingSosIds.contains(incidentId)) {
            return _activeBrakingIncident.value?.takeIf { it.incidentId == incidentId }
                ?: brakingIncidentDao.getIncidentById(incidentId)
        }
        dispatchedBrakingSosIds.add(incidentId)

        brakingCountdownJob?.cancel()
        brakingCountdownJob = null

        val contactList = contactsDao.getAllContacts().first()
        val currentLoc = _currentLocation.value
        val (message, isStale) = formatEmergencyBrakingSosMessage(baseIncident, currentLoc, nowMs)

        val updatedLat = currentLoc?.latitude ?: baseIncident.latitude
        val updatedLon = currentLoc?.longitude ?: baseIncident.longitude
        val updatedAcc = if (currentLoc?.hasAccuracy() == true) currentLoc.accuracy else baseIncident.locationAccuracyMeters
        val updatedLocTime = currentLoc?.time?.takeIf { it > 0L } ?: baseIncident.locationTimestamp

        val finalIncident: EmergencyBrakingIncident
        if (contactList.isEmpty()) {
            _lastSosDispatchStatus.value = "No contacts configured"
            finalIncident = baseIncident.copy(
                latitude = updatedLat,
                longitude = updatedLon,
                locationAccuracyMeters = updatedAcc,
                locationTimestamp = updatedLocTime,
                isLocationStale = isStale,
                status = "NO_CONTACTS_CONFIGURED",
                sosDispatchedAt = nowMs,
                dispatchSummary = "SOS initiated, but no emergency contacts are configured."
            )
        } else {
            val hasSmsPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                getApplication(),
                android.Manifest.permission.SEND_SMS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (hasSmsPerm) {
                var attemptedCount = 0
                for (contact in contactList) {
                    try {
                        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            getApplication<Application>().getSystemService(SmsManager::class.java)
                        } else {
                            SmsManager.getDefault()
                        }
                        if (smsManager != null) {
                            val parts = smsManager.divideMessage(message)
                            if (parts != null && parts.size > 1) {
                                smsManager.sendMultipartTextMessage(contact.phoneNumber, null, parts, null, null)
                            } else {
                                smsManager.sendTextMessage(contact.phoneNumber, null, message, null, null)
                            }
                            attemptedCount++
                        }
                    } catch (e: Exception) {
                        Log.e("MainViewModel", "Direct SMS submission error for ${contact.phoneNumber}", e)
                    }
                }

                if (attemptedCount > 0) {
                    _lastSosDispatchStatus.value = "SMS submission attempted ($attemptedCount contact(s))"
                    finalIncident = baseIncident.copy(
                        latitude = updatedLat,
                        longitude = updatedLon,
                        locationAccuracyMeters = updatedAcc,
                        locationTimestamp = updatedLocTime,
                        isLocationStale = isStale,
                        status = "SMS_SUBMISSION_ATTEMPTED",
                        sosDispatchedAt = nowMs,
                        dispatchSummary = "SOS initiated: SMS submission attempted to $attemptedCount contact(s)."
                    )
                } else {
                    openSmsComposerFallback(contactList, message)
                    _lastSosDispatchStatus.value = "SMS composer opened"
                    finalIncident = baseIncident.copy(
                        latitude = updatedLat,
                        longitude = updatedLon,
                        locationAccuracyMeters = updatedAcc,
                        locationTimestamp = updatedLocTime,
                        isLocationStale = isStale,
                        status = "SMS_COMPOSER_OPENED",
                        sosDispatchedAt = nowMs,
                        dispatchSummary = "SOS initiated: Direct SMS failed; prefilled SMS composer opened for ${contactList.size} contact(s)."
                    )
                }
            } else {
                openSmsComposerFallback(contactList, message)
                _lastSosDispatchStatus.value = "SMS composer opened"
                finalIncident = baseIncident.copy(
                    latitude = updatedLat,
                    longitude = updatedLon,
                    locationAccuracyMeters = updatedAcc,
                    locationTimestamp = updatedLocTime,
                    isLocationStale = isStale,
                    status = "SMS_COMPOSER_OPENED",
                    sosDispatchedAt = nowMs,
                    dispatchSummary = "SOS initiated: SEND_SMS permission not granted; prefilled SMS composer opened for ${contactList.size} contact(s)."
                )
            }
        }

        _activeBrakingIncident.value = finalIncident
        brakingIncidentDao.insertIncident(finalIncident)
        brakingIncidentDao.updateIncident(finalIncident)
        historyDao.insertHistory(
            AlertHistory(
                timestamp = nowMs,
                type = "Emergency Braking SOS (${finalIncident.status})",
                description = "${finalIncident.dispatchSummary} Message: $message"
            )
        )
        return finalIncident
    }

    private fun openSmsComposerFallback(contacts: List<EmergencyContact>, messageBody: String) {
        try {
            val recipients = contacts.joinToString(separator = ";") { it.phoneNumber.trim() }
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$recipients")
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(smsIntent)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Unable to open SMS composer fallback", e)
        }
    }

    private fun postEmergencyBrakingNotification(incident: EmergencyBrakingIncident) {
        try {
            val app = getApplication<Application>()
            val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    BRAKING_ALERT_CHANNEL_ID,
                    "Emergency Braking Safety Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High-priority alerts for sudden vehicle deceleration above 60 km/h"
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }

            val tapIntent = Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("braking_incident_id", incident.incidentId)
            }
            val pendingTap = PendingIntent.getActivity(
                app,
                BRAKING_ALERT_NOTIFICATION_ID,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(app, BRAKING_ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Possible emergency braking detected.")
                .setContentText("Are you safe? Tap to confirm 'I'M SAFE' or send SOS (${"%.0f".format(incident.preBrakingSpeedKmh)} → ${"%.0f".format(incident.postBrakingSpeedKmh)} km/h).")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingTap)
                .setFullScreenIntent(pendingTap, true)
                .build()

            nm.notify(BRAKING_ALERT_NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.w("MainViewModel", "Failed to post emergency braking notification", e)
        }
    }

    private fun cancelEmergencyBrakingNotification() {
        try {
            val nm = getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(BRAKING_ALERT_NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.w("MainViewModel", "Failed to cancel emergency braking notification", e)
        }
    }

    fun getDispatchedBrakingSosCountForIncident(incidentId: String): Int {
        return if (dispatchedBrakingSosIds.contains(incidentId)) 1 else 0
    }
    
    fun simulateDeviation() {
        isDeviationIncidentActive = true
        isDeviationIncidentAcknowledged = false
        isRouteDeviationWarning.value = true
        _showDeviationWarning.value = true
        _safetyLevel.value = "Deviation Detected"
    }
    
    fun simulateUnexpectedStop() {
        if (!_stationarySafetyCheckEnabled.value) return
        stationaryAlertCount++
        val incidentId = "stationary_${System.currentTimeMillis()}_$stationaryAlertCount"
        _stationaryIncidentId.value = incidentId
        _stationarySafetyState.value = StationarySafetyState.ALERT_ACTIVE
        isInactiveWarning.value = true
        _showMovementPrompt.value = true
        _safetyLevel.value = "Stationary Alert"
        startStationaryAlertCountdown(incidentId)
    }

    fun acknowledgeStationarySafe(nowMs: Long = System.currentTimeMillis()) {
        stationaryCountdownJob?.cancel()
        stationaryCountdownJob = null
        val incidentId = _stationaryIncidentId.value
        if (incidentId != null) {
            acknowledgedStationaryIncidentIds.add(incidentId)
        }
        _stationarySafetyState.value = if (_stationarySafetyCheckEnabled.value) {
            StationarySafetyState.ACKNOWLEDGED
        } else {
            StationarySafetyState.DISABLED
        }
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        _stationaryAlertRemainingSeconds.value = 0
        lastLocationTime = nowMs
        if (_isJourneyActive.value && _safetyLevel.value == "Stationary Alert") {
            _safetyLevel.value = "High"
        }
        viewModelScope.launch {
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = nowMs,
                    type = "Stationary Safety Check — Safe",
                    description = "User confirmed 'I'M SAFE' during Stationary Safety Check (${incidentId ?: "manual"}). Pending automatic SOS cancelled."
                )
            )
        }
    }

    fun cancelStationaryAlert(nowMs: Long = System.currentTimeMillis()) {
        stationaryCountdownJob?.cancel()
        stationaryCountdownJob = null
        val incidentId = _stationaryIncidentId.value
        if (incidentId != null) {
            cancelledStationaryIncidentIds.add(incidentId)
        }
        _stationarySafetyState.value = if (_stationarySafetyCheckEnabled.value) {
            StationarySafetyState.CANCELLED
        } else {
            StationarySafetyState.DISABLED
        }
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        _stationaryAlertRemainingSeconds.value = 0
        lastLocationTime = nowMs
        if (_isJourneyActive.value && _safetyLevel.value == "Stationary Alert") {
            _safetyLevel.value = "High"
        }
    }

    fun triggerStationarySos(nowMs: Long = System.currentTimeMillis()) {
        if (!_stationarySafetyCheckEnabled.value) return
        stationaryCountdownJob?.cancel()
        stationaryCountdownJob = null
        val incidentKey = _stationaryIncidentId.value ?: "stationary_incident_$stationaryAlertCount"
        if (acknowledgedStationaryIncidentIds.contains(incidentKey) ||
            cancelledStationaryIncidentIds.contains(incidentKey)
        ) {
            return
        }
        _showMovementPrompt.value = false
        isInactiveWarning.value = false
        if (dispatchedStationarySosIncidentIds.add(incidentKey)) {
            _stationarySafetyState.value = StationarySafetyState.SOS_PENDING
            stationarySosDispatchCount++
            triggerManualSOS()
            _stationarySafetyState.value = StationarySafetyState.SOS_DISPATCHED
            viewModelScope.launch {
                historyDao.insertHistory(
                    AlertHistory(
                        timestamp = nowMs,
                        type = "Stationary Safety Check SOS",
                        description = "SOS dispatched after Stationary Safety Check alert ($incidentKey)."
                    )
                )
            }
        } else {
            Log.d("StationarySafetyCheck", "Blocked duplicate SOS dispatch for stationary incident $incidentKey")
        }
    }
    
    fun respondToMovementPrompt(isSafe: Boolean) {
        if (isSafe) {
            acknowledgeStationarySafe()
        } else {
            triggerStationarySos()
        }
    }

    fun dismissDeviationWarning() {
        _showDeviationWarning.value = false
        isDeviationIncidentAcknowledged = true
        isRouteDeviationWarning.value = false
        if (lastEvaluatedLocationTimeMs > 0L) {
            lastDeviationAlertTimestampMs = max(lastDeviationAlertTimestampMs, lastEvaluatedLocationTimeMs)
        }
        if (_isJourneyActive.value && _safetyLevel.value == "Deviation Detected") {
            _safetyLevel.value = "High"
        }
        _routeDeviationStatusText.value = "Off-route acknowledged (I Am Safe)"
        viewModelScope.launch {
            historyDao.insertHistory(
                AlertHistory(
                    timestamp = System.currentTimeMillis(),
                    type = "Off-Route Alert — Safe",
                    description = "User confirmed 'I Am Safe' after off-route deviation (${"%.0f".format(_routeDeviationDistanceMeters.value)}m from route)."
                )
            )
        }
    }
    
    fun respondToDeviationPrompt(isSafe: Boolean) {
        if (isSafe) {
            dismissDeviationWarning()
        } else {
            _showDeviationWarning.value = false
            isRouteDeviationWarning.value = false
            isDeviationIncidentAcknowledged = true
            val incidentKey = currentDeviationIncidentId.ifEmpty { "offroute_incident_$deviationWarningCount" }
            if (dispatchedDeviationSosIncidentIds.add(incidentKey)) {
                deviationSosDispatchCount++
                _routeDeviationStatusText.value = "SOS Triggered for Off-Route Incident"
                triggerManualSOS()
                viewModelScope.launch {
                    historyDao.insertHistory(
                        AlertHistory(
                            timestamp = System.currentTimeMillis(),
                            type = "Off-Route SOS Triggered",
                            description = "User triggered SOS from Off-Route Deviation alert (${"%.0f".format(_routeDeviationDistanceMeters.value)}m from route)."
                        )
                    )
                }
            } else {
                Log.d("OffRouteDetector", "Blocked duplicate SOS dispatch for off-route incident $incidentKey")
            }
        }
    }
    
    fun retryGpsConnection() {
        stopLocationUpdates()
        startLocationUpdates()
    }
    
    private fun clearFirebaseSafeWalk() {
        // stub
    }

}
