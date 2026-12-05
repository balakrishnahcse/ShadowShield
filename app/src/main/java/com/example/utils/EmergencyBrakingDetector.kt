package com.example.utils

import android.location.Location
import java.util.UUID
import kotlin.math.max

typealias EmergencyBrakingEvent = EmergencyBrakingDetector.DetectedBrakingEvent

/**
 * Dedicated, thread-safe, deterministic detector for sudden vehicle deceleration
 * ("Emergency Braking Safety Alert") from >= 60 km/h.
 *
 * Requirements enforced:
 * 1. Feature must be explicitly enabled by the user ([isEnabled] == true).
 * 2. Requires valid, accurate (<= [maxAcceptableAccuracyMeters]), fresh GPS speed samples.
 * 3. Pre-braking vehicle speed must be at least [minPreBrakingSpeedKmh] (default 60.0 km/h).
 *    Speeds below 60.0 km/h (e.g., 59.0 km/h) never trigger.
 * 4. Requires substantial speed drop (>= [minSpeedDropKmh]) and deceleration rate
 *    (>= [minDecelerationMps2]) within a short time window (400ms..4500ms).
 * 5. Rejects single-sample GPS spikes: requires either corroborating accelerometer
 *    deceleration/impact (>= [minCorroboratingAccelG]) OR at least two consecutive
 *    valid post-braking GPS samples confirming sustained deceleration.
 * 6. Prevents repeated alerts for the same incident while an incident is active or within cooldown.
 */
class EmergencyBrakingDetector(
    var isEnabled: Boolean = true,
    var minPreBrakingSpeedKmh: Float = DEFAULT_MIN_PRE_BRAKING_SPEED_KMH,
    var minSpeedDropKmh: Float = DEFAULT_MIN_SPEED_DROP_KMH,
    var minDecelerationMps2: Float = DEFAULT_MIN_DECELERATION_MPS2,
    var minCorroboratingAccelG: Float = DEFAULT_MIN_ACCEL_G,
    var maxAcceptableAccuracyMeters: Float = DEFAULT_MAX_GPS_ACCURACY_METERS,
    var incidentCooldownMs: Long = DEFAULT_INCIDENT_COOLDOWN_MS
) {
    companion object {
        const val DEFAULT_MIN_PRE_BRAKING_SPEED_KMH = 60.0f
        const val DEFAULT_MIN_SPEED_DROP_KMH = 25.0f
        const val DEFAULT_MIN_DECELERATION_MPS2 = 4.5f // ~16.2 km/h per second
        const val DEFAULT_MIN_DECEL_MPS2 = DEFAULT_MIN_DECELERATION_MPS2
        const val DEFAULT_MIN_ACCEL_G = 1.35f
        const val DEFAULT_MAX_GPS_ACCURACY_METERS = 40.0f
        const val DEFAULT_INCIDENT_COOLDOWN_MS = 20_000L
        const val SHORT_WINDOW_MS = 4_500L
        const val MIN_SAMPLE_INTERVAL_MS = 400L
        const val MAX_PLAUSIBLE_DECEL_MPS2 = 22.0f // ~2.25 G max tire/impact road deceleration without crash sensor
    }

    var isFeatureEnabled: Boolean
        get() = isEnabled
        set(value) {
            isEnabled = value
        }

    var minDecelRateMps2: Float
        get() = minDecelerationMps2
        set(value) {
            minDecelerationMps2 = value
        }

    data class GpsSpeedSample(
        val timestampMs: Long,
        val speedKmh: Float,
        val accuracyMeters: Float,
        val latitude: Double = 0.0,
        val longitude: Double = 0.0
    )

    data class AccelSample(
        val timestampMs: Long,
        val magnitudeG: Float
    )

    data class DetectedBrakingEvent(
        val incidentId: String,
        val timestampMs: Long,
        val preBrakingSpeedKmh: Float,
        val postBrakingSpeedKmh: Float,
        val speedDropKmh: Float,
        val peakDecelerationMps2: Float,
        val accelerometerPeakG: Float,
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float
    ) {
        val decelerationMps2: Float
            get() = peakDecelerationMps2
        val peakAccelerometerG: Float
            get() = accelerometerPeakG
        val locationAccuracyMeters: Float
            get() = accuracyMeters
        val locationTimestampMs: Long
            get() = timestampMs
    }

    private val gpsHistory = ArrayDeque<GpsSpeedSample>()
    private val accelHistory = ArrayDeque<AccelSample>()

    private var activeIncidentId: String? = null
    private var lastIncidentTimestampMs: Long = 0L
    private var pendingCandidate: PendingBrakingCandidate? = null
    private var incidentSequence = 0

    private data class PendingBrakingCandidate(
        val preSample: GpsSpeedSample,
        val firstDropSample: GpsSpeedSample,
        val speedDropKmh: Float,
        val decelMps2: Float
    )

    @Synchronized
    fun isEligiblePreBrakingSpeed(speedKmh: Float): Boolean {
        return !speedKmh.isNaN() && !speedKmh.isInfinite() && speedKmh >= minPreBrakingSpeedKmh
    }

    @Synchronized
    fun isSpeedEligibleForEmergencyBraking(speedKmh: Float): Boolean {
        return isEligiblePreBrakingSpeed(speedKmh)
    }

    @Synchronized
    fun recordAccelerometerMagnitudeG(timestampMs: Long, magnitudeG: Float) {
        if (!isEnabled || magnitudeG.isNaN() || magnitudeG.isInfinite() || magnitudeG < 0f) return
        accelHistory.addLast(AccelSample(timestampMs, magnitudeG))
        pruneHistory(timestampMs)
    }

    @Synchronized
    fun recordAccelerometerMagnitudeG(magnitudeG: Float, timestampMs: Long) {
        recordAccelerometerMagnitudeG(timestampMs, magnitudeG)
    }

    @Synchronized
    fun evaluateGpsLocation(location: Location, nowMs: Long = if (location.time > 0L) location.time else System.currentTimeMillis()): DetectedBrakingEvent? {
        if (!isEnabled) return null
        if (!location.hasSpeed()) return null
        val accuracy = if (location.hasAccuracy() && location.accuracy > 0f) location.accuracy else maxAcceptableAccuracyMeters
        val speedKmh = (location.speed * 3.6f).coerceAtLeast(0f)
        return evaluateGpsSample(
            GpsSpeedSample(
                timestampMs = nowMs,
                speedKmh = speedKmh,
                accuracyMeters = accuracy,
                latitude = location.latitude,
                longitude = location.longitude
            )
        )
    }

    @Synchronized
    fun processGpsSample(
        speedKmh: Float,
        isSpeedReliable: Boolean,
        accuracyMeters: Float,
        latitude: Double,
        longitude: Double,
        sampleTimestampMs: Long
    ): DetectedBrakingEvent? {
        if (!isSpeedReliable) return null
        return evaluateGpsSample(
            GpsSpeedSample(
                timestampMs = sampleTimestampMs,
                speedKmh = speedKmh,
                accuracyMeters = accuracyMeters,
                latitude = latitude,
                longitude = longitude
            )
        )
    }

    @Synchronized
    fun evaluateGpsSample(sample: GpsSpeedSample): DetectedBrakingEvent? {
        if (!isEnabled) return null

        // Reject invalid, negative, or inaccurate GPS measurements
        if (sample.speedKmh.isNaN() || sample.speedKmh.isInfinite() || sample.speedKmh < 0f) return null
        if (sample.accuracyMeters <= 0f || sample.accuracyMeters > maxAcceptableAccuracyMeters) return null

        // Reject duplicate or out-of-order timestamps
        val lastSample = gpsHistory.lastOrNull()
        if (lastSample != null && sample.timestampMs <= lastSample.timestampMs) {
            return null
        }

        // Reject single-sample impossible upward jump from previous sample
        if (lastSample != null) {
            val dtSec = (sample.timestampMs - lastSample.timestampMs) / 1000.0f
            if (dtSec in 0.01f..2.5f) {
                val accelMps2 = ((sample.speedKmh - lastSample.speedKmh) / 3.6f) / dtSec
                if (accelMps2 > 18.0f) {
                    // Implausible instantaneous upward GPS speed spike (> 64.8 km/h/s)
                    return null
                }
            }
        }

        pruneHistory(sample.timestampMs)
        gpsHistory.addLast(sample)

        // Do not trigger repeated alerts while an incident is active or within cooldown
        if (activeIncidentId != null) return null
        if (lastIncidentTimestampMs > 0L && (sample.timestampMs - lastIncidentTimestampMs) < incidentCooldownMs) {
            return null
        }

        val peakAccelG = getPeakAccelerometerG(sample.timestampMs)
        val hasAccelerometerCorroboration = peakAccelG >= minCorroboratingAccelG

        // 1. Check if we already had a pending candidate on the previous GPS sample and this second
        //    consecutive valid sample confirms the vehicle remained decelerated (rejecting 1-sample spikes)
        pendingCandidate?.let { candidate ->
            val timeSincePreMs = sample.timestampMs - candidate.preSample.timestampMs
            val sustainedDropKmh = candidate.preSample.speedKmh - sample.speedKmh
            if (timeSincePreMs <= SHORT_WINDOW_MS + 1500L && sustainedDropKmh >= minSpeedDropKmh) {
                val dtSec = (sample.timestampMs - candidate.preSample.timestampMs) / 1000.0f
                val sustainedDecelMps2 = if (dtSec > 0f) (sustainedDropKmh / 3.6f) / dtSec else candidate.decelMps2
                val peakDecel = max(candidate.decelMps2, sustainedDecelMps2)
                pendingCandidate = null
                return triggerIncident(
                    timestampMs = sample.timestampMs,
                    preSpeedKmh = candidate.preSample.speedKmh,
                    postSpeedKmh = sample.speedKmh,
                    speedDropKmh = sustainedDropKmh,
                    peakDecelMps2 = peakDecel,
                    peakAccelG = peakAccelG,
                    sample = sample
                )
            } else {
                // Vehicle speed bounced right back up -> single-sample GPS spike rejected!
                pendingCandidate = null
            }
        }

        // 2. Look for an eligible pre-braking speed (>= 60 km/h) in the recent short window
        //    that satisfies the minimum speed drop and maximizes the deceleration rate (most recent onset of braking).
        val preBrakingSample = gpsHistory
            .filter {
                val dt = sample.timestampMs - it.timestampMs
                val drop = it.speedKmh - sample.speedKmh
                dt in MIN_SAMPLE_INTERVAL_MS..SHORT_WINDOW_MS &&
                    isEligiblePreBrakingSpeed(it.speedKmh) &&
                    drop >= minSpeedDropKmh
            }
            .maxByOrNull {
                val dtSec = (sample.timestampMs - it.timestampMs) / 1000.0f
                val drop = it.speedKmh - sample.speedKmh
                if (dtSec > 0f) (drop / 3.6f) / dtSec else 0f
            }
            ?: return null

        val speedDropKmh = preBrakingSample.speedKmh - sample.speedKmh
        val dtSeconds = (sample.timestampMs - preBrakingSample.timestampMs) / 1000.0f
        if (dtSeconds <= 0f) return null

        val decelMps2 = (speedDropKmh / 3.6f) / dtSeconds
        if (decelMps2 < minDecelerationMps2) {
            // Normal gentle braking (e.g. slowing gradually for a traffic light)
            return null
        }

        // If deceleration exceeds road physics without accelerometer corroboration, treat as candidate
        // requiring a second consecutive GPS sample (or reject if completely instantaneous)
        if (hasAccelerometerCorroboration) {
            // Confirmed immediately by both valid GPS speed drop from >= 60 km/h AND accelerometer spike
            return triggerIncident(
                timestampMs = sample.timestampMs,
                preSpeedKmh = preBrakingSample.speedKmh,
                postSpeedKmh = sample.speedKmh,
                speedDropKmh = speedDropKmh,
                peakDecelMps2 = decelMps2,
                peakAccelG = peakAccelG,
                sample = sample
            )
        } else if (decelMps2 <= MAX_PLAUSIBLE_DECEL_MPS2) {
            // Store as pending candidate and require the next consecutive valid GPS fix to confirm
            // the speed stayed low (prevents any single-sample GPS dropout/spike from triggering)
            pendingCandidate = PendingBrakingCandidate(
                preSample = preBrakingSample,
                firstDropSample = sample,
                speedDropKmh = speedDropKmh,
                decelMps2 = decelMps2
            )
        }

        return null
    }

    @Synchronized
    private fun triggerIncident(
        timestampMs: Long,
        preSpeedKmh: Float,
        postSpeedKmh: Float,
        speedDropKmh: Float,
        peakDecelMps2: Float,
        peakAccelG: Float,
        sample: GpsSpeedSample
    ): DetectedBrakingEvent {
        incidentSequence++
        val id = "eb-${timestampMs}-${incidentSequence}-${UUID.randomUUID().toString().take(6)}"
        activeIncidentId = id
        lastIncidentTimestampMs = timestampMs
        return DetectedBrakingEvent(
            incidentId = id,
            timestampMs = timestampMs,
            preBrakingSpeedKmh = preSpeedKmh,
            postBrakingSpeedKmh = postSpeedKmh,
            speedDropKmh = speedDropKmh,
            peakDecelerationMps2 = peakDecelMps2,
            accelerometerPeakG = peakAccelG,
            latitude = sample.latitude,
            longitude = sample.longitude,
            accuracyMeters = sample.accuracyMeters
        )
    }

    @Synchronized
    fun acknowledgeOrResolveIncident(incidentId: String? = null) {
        if (incidentId == null || activeIncidentId == incidentId) {
            activeIncidentId = null
            pendingCandidate = null
        }
    }

    @Synchronized
    fun onIncidentAcknowledgedOrResolved(nowMs: Long = System.currentTimeMillis()) {
        activeIncidentId = null
        pendingCandidate = null
        lastIncidentTimestampMs = nowMs
    }

    @Synchronized
    fun getActiveIncidentId(): String? = activeIncidentId

    @Synchronized
    fun reset() {
        gpsHistory.clear()
        accelHistory.clear()
        activeIncidentId = null
        lastIncidentTimestampMs = 0L
        pendingCandidate = null
    }

    private fun getPeakAccelerometerG(nowMs: Long): Float {
        var peak = 0f
        for (a in accelHistory) {
            if (nowMs - a.timestampMs in 0L..SHORT_WINDOW_MS) {
                if (a.magnitudeG > peak) peak = a.magnitudeG
            }
        }
        return peak
    }

    private fun pruneHistory(nowMs: Long) {
        while (gpsHistory.isNotEmpty() && (nowMs - gpsHistory.first().timestampMs) > SHORT_WINDOW_MS + 2000L) {
            gpsHistory.removeFirst()
        }
        while (accelHistory.isNotEmpty() && (nowMs - accelHistory.first().timestampMs) > SHORT_WINDOW_MS + 2000L) {
            accelHistory.removeFirst()
        }
    }
}
