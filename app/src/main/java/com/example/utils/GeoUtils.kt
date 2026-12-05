package com.example.utils

import android.hardware.SensorManager
import android.location.Location
import android.view.Surface
import org.osmdroid.util.GeoPoint
import kotlin.math.*

object GeoUtils {
    private const val EARTH_RADIUS = 6371009.0 // meters

    /**
     * Great-circle Haversine distance in meters between two GeoPoints.
     */
    fun distanceBetweenMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lon1 = Math.toRadians(a.longitude)
        val lat2 = Math.toRadians(b.latitude)
        val lon2 = Math.toRadians(b.longitude)
        return distanceRadians(lat1, lon1, lat2, lon2)
    }

    /**
     * Shortest geographic distance in meters from point [p] to line segment [a]-[b].
     * Uses local equirectangular tangent-plane projection to find the closest point on
     * segment [a]-[b] (clamped to [0, 1]) and computes the exact Haversine distance to that point.
     */
    fun distanceToLine(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
        if (a.latitude == b.latitude && a.longitude == b.longitude) {
            return distanceBetweenMeters(p, a)
        }

        val meanLatRad = Math.toRadians((a.latitude + b.latitude + p.latitude) / 3.0)
        val cosLat = cos(meanLatRad).coerceAtLeast(1e-6)

        val ax = a.longitude * cosLat
        val ay = a.latitude
        val bx = b.longitude * cosLat
        val by = b.latitude
        val px = p.longitude * cosLat
        val py = p.latitude

        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-16) {
            return distanceBetweenMeters(p, a)
        }

        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0.0, 1.0)
        val closestLat = a.latitude + t * (b.latitude - a.latitude)
        val closestLon = a.longitude + t * (b.longitude - a.longitude)

        return distanceRadians(
            Math.toRadians(p.latitude),
            Math.toRadians(p.longitude),
            Math.toRadians(closestLat),
            Math.toRadians(closestLon)
        )
    }

    /**
     * Minimum geographic distance in meters from [point] to any segment of [polyline].
     * Returns Double.POSITIVE_INFINITY if [polyline] is empty.
     */
    fun minDistanceToPathMeters(point: GeoPoint, polyline: List<GeoPoint>): Double {
        if (polyline.isEmpty()) return Double.POSITIVE_INFINITY
        if (polyline.size == 1) return distanceBetweenMeters(point, polyline[0])

        var minDistance = Double.POSITIVE_INFINITY
        for (i in 0 until polyline.size - 1) {
            val dist = distanceToLine(point, polyline[i], polyline[i + 1])
            if (dist < minDistance) {
                minDistance = dist
            }
        }
        return minDistance
    }

    private fun distanceRadians(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = lat2 - lat1
        val dLon = lon2 - lon1
        val a = sin(dLat / 2).pow(2.0) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2.0)
        return 2.0 * atan2(sqrt(a.coerceIn(0.0, 1.0)), sqrt((1.0 - a).coerceIn(0.0, 1.0))) * EARTH_RADIUS
    }

    fun isLocationOnPath(point: GeoPoint, polyline: List<GeoPoint>, tolerance: Double): Boolean {
        if (polyline.isEmpty() || tolerance < 0.0) return false
        return minDistanceToPathMeters(point, polyline) <= tolerance
    }

    /**
     * Calculates the remaining road distance in meters along [polyline] from the point on the
     * route closest to [point] to the final destination vertex of [polyline].
     *
     * Returns null if [polyline] has fewer than 2 points or if [point] is farther than
     * [maxSnapDistanceMeters] from the route (meaning remaining road distance cannot be
     * reliably derived from the active route geometry).
     */
    fun calculateRemainingRouteDistanceMeters(
        point: GeoPoint,
        polyline: List<GeoPoint>,
        maxSnapDistanceMeters: Double = 150.0
    ): Double? {
        if (polyline.size < 2) return null

        var bestSegmentIndex = -1
        var bestDistanceToSegment = Double.POSITIVE_INFINITY
        var bestProjectedPoint: GeoPoint? = null

        for (i in 0 until polyline.size - 1) {
            val a = polyline[i]
            val b = polyline[i + 1]
            val proj = projectPointOntoSegment(point, a, b)
            val dist = distanceBetweenMeters(point, proj)
            if (dist < bestDistanceToSegment) {
                bestDistanceToSegment = dist
                bestSegmentIndex = i
                bestProjectedPoint = proj
            }
        }

        if (bestSegmentIndex < 0 || bestProjectedPoint == null || bestDistanceToSegment > maxSnapDistanceMeters) {
            return null
        }

        // Distance from projected point on current segment to end of that segment
        var remainingMeters = distanceBetweenMeters(bestProjectedPoint, polyline[bestSegmentIndex + 1])

        // Sum lengths of all subsequent road segments to destination
        for (k in (bestSegmentIndex + 1) until (polyline.size - 1)) {
            remainingMeters += distanceBetweenMeters(polyline[k], polyline[k + 1])
        }

        return remainingMeters.coerceAtLeast(0.0)
    }

    private fun projectPointOntoSegment(p: GeoPoint, a: GeoPoint, b: GeoPoint): GeoPoint {
        if (a.latitude == b.latitude && a.longitude == b.longitude) {
            return a
        }
        val meanLatRad = Math.toRadians((a.latitude + b.latitude + p.latitude) / 3.0)
        val cosLat = cos(meanLatRad).coerceAtLeast(1e-6)

        val ax = a.longitude * cosLat
        val ay = a.latitude
        val bx = b.longitude * cosLat
        val by = b.latitude
        val px = p.longitude * cosLat
        val py = p.latitude

        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-16) {
            return a
        }

        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0.0, 1.0)
        val closestLat = a.latitude + t * (b.latitude - a.latitude)
        val closestLon = a.longitude + t * (b.longitude - a.longitude)
        return GeoPoint(closestLat, closestLon)
    }

    /**
     * Forward geographic azimuth in degrees [0, 360) from [from] to [to].
     */
    fun computeBearingDegrees(from: GeoPoint, to: GeoPoint): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lon1 = Math.toRadians(from.longitude)
        val lat2 = Math.toRadians(to.latitude)
        val lon2 = Math.toRadians(to.longitude)
        val dLon = lon2 - lon1
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val brngDeg = Math.toDegrees(atan2(y, x))
        return (((brngDeg + 360.0) % 360.0)).toFloat()
    }

    /**
     * Smoothly interpolates between two [GeoPoint] coordinates for [fraction] in [0f, 1f].
     */
    fun interpolateGeoPoint(from: GeoPoint, to: GeoPoint, fraction: Float): GeoPoint {
        val t = fraction.coerceIn(0f, 1f).toDouble()
        val lat = from.latitude + (to.latitude - from.latitude) * t
        val lon = from.longitude + (to.longitude - from.longitude) * t
        return GeoPoint(lat, lon)
    }

    /**
     * Smoothly interpolates between two compass bearings [fromDegrees] and [toDegrees] in [0, 360)
     * along the shortest angular arc (handling 359° -> 1° North wraparound cleanly).
     */
    fun interpolateBearingDegrees(fromDegrees: Float, toDegrees: Float, fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        val startNorm = ((fromDegrees % 360f) + 360f) % 360f
        val endNorm = ((toDegrees % 360f) + 360f) % 360f
        val shortestDelta = ((endNorm - startNorm + 540f) % 360f) - 180f
        return (((startNorm + shortestDelta * t) % 360f) + 360f) % 360f
    }

    /**
     * Returns the signed shortest angular difference in degrees `[-180, 180)` from [fromDegrees] to [toDegrees].
     * - Negative values indicate a counter-clockwise (left) rotation.
     * - Positive values indicate a clockwise (right) rotation.
     */
    fun shortestSignedAngleDeltaDegrees(fromDegrees: Float, toDegrees: Float): Float {
        val startNorm = ((fromDegrees % 360f) + 360f) % 360f
        val endNorm = ((toDegrees % 360f) + 360f) % 360f
        return ((endNorm - startNorm + 540f) % 360f) - 180f
    }

    /**
     * Responsive circular low-pass filter for device orientation sensor headings in `[0, 360)`.
     * - Interpolates across the `0°/360°` boundary using the shortest signed angle.
     * - Filters micro-jitter below [deadbandDegrees] while responding immediately with low latency
     *   when the user turns the phone left or right.
     */
    fun filterOrientationHeadingDegrees(
        rawHeadingDegrees: Float,
        previousFilteredDegrees: Float?,
        deadbandDegrees: Float = 0.5f
    ): Float {
        val normalizedRaw = ((rawHeadingDegrees % 360f) + 360f) % 360f
        if (previousFilteredDegrees == null || !previousFilteredDegrees.isFinite()) {
            return normalizedRaw
        }
        val prevNorm = ((previousFilteredDegrees % 360f) + 360f) % 360f
        val delta = shortestSignedAngleDeltaDegrees(prevNorm, normalizedRaw)
        val absDelta = abs(delta)
        if (absDelta < deadbandDegrees) {
            return prevNorm
        }
        val alpha = when {
            absDelta >= 12f -> 0.80f
            absDelta >= 4f -> 0.65f
            else -> 0.42f
        }
        return (((prevNorm + delta * alpha) % 360f) + 360f) % 360f
    }

    /**
     * Converts a 3x3 device rotation matrix into a display-adjusted geographic azimuth in degrees `[0, 360)`.
     * - Accounts for screen rotation ([Surface.ROTATION_0], [Surface.ROTATION_90], [Surface.ROTATION_180], [Surface.ROTATION_270])
     *   using [SensorManager.remapCoordinateSystem].
     * - Accounts for upright/tilted device posture to prevent pitch gimbal-lock flips when the user holds the phone vertically.
     * - Applies optional magnetic [declinationDegrees] correction.
     */
    fun extractDisplayAdjustedAzimuthDegrees(
        rotationMatrix: FloatArray,
        surfaceRotation: Int = Surface.ROTATION_0,
        declinationDegrees: Float = 0f
    ): Float? {
        if (rotationMatrix.size < 9) return null
        for (i in 0 until 9) {
            if (!rotationMatrix[i].isFinite()) return null
        }

        val (axisX, axisY) = when (surfaceRotation) {
            Surface.ROTATION_90 -> Pair(SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X)
            Surface.ROTATION_180 -> Pair(SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y)
            Surface.ROTATION_270 -> Pair(SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X)
            else -> Pair(SensorManager.AXIS_X, SensorManager.AXIS_Y)
        }

        val screenAdjustedMatrix = FloatArray(9)
        val remappedOk = SensorManager.remapCoordinateSystem(
            rotationMatrix,
            axisX,
            axisY,
            screenAdjustedMatrix
        )
        val activeMatrix = if (remappedOk) screenAdjustedMatrix else rotationMatrix

        // If the phone is tilted steeply upright (> ~48 degrees, |sin(pitch)| > 0.75), remap Y -> Z
        // so the forward-facing axis avoids gimbal lock near 90° pitch.
        val finalMatrix = if (abs(activeMatrix[7]) > 0.75f) {
            val uprightMatrix = FloatArray(9)
            if (SensorManager.remapCoordinateSystem(
                    activeMatrix,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Z,
                    uprightMatrix
                )
            ) {
                uprightMatrix
            } else {
                activeMatrix
            }
        } else {
            activeMatrix
        }

        val orientationAngles = FloatArray(3)
        SensorManager.getOrientation(finalMatrix, orientationAngles)
        val azimuthRad = orientationAngles[0]
        if (!azimuthRad.isFinite()) return null

        val azimuthDeg = Math.toDegrees(azimuthRad.toDouble()).toFloat() +
            (if (declinationDegrees.isFinite()) declinationDegrees else 0f)
        return ((azimuthDeg % 360f) + 360f) % 360f
    }

    /**
     * Computes the clockwise screen-relative angle `[0, 360)` of the navigation arrow when the map
     * camera has a clockwise bearing of [mapCameraBearingClockwiseDegrees] (or OSMDroid `mapOrientation = -mapCameraBearingClockwiseDegrees`).
     */
    fun computeScreenRelativeArrowAngleDegrees(
        headingDegrees: Float,
        mapCameraBearingClockwiseDegrees: Float = 0f
    ): Float {
        val normHeading = ((headingDegrees % 360f) + 360f) % 360f
        val normCamera = ((mapCameraBearingClockwiseDegrees % 360f) + 360f) % 360f
        return (((normHeading - normCamera) % 360f) + 360f) % 360f
    }

    /**
     * Validates that latitude and longitude are finite, within geographic bounds, and not
     * uninitialized `(0.0, 0.0)` null-island hardware artifacts.
     */
    fun isValidGpsCoordinate(lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite()) return false
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) return false
        if (abs(lat) < 1e-5 && abs(lon) < 1e-5) return false
        return true
    }

    /**
     * Validates a [Location] fix for finite coordinates, non-null-island position, and valid positive accuracy.
     */
    fun isValidGpsLocation(location: Location?): Boolean {
        if (location == null) return false
        if (!isValidGpsCoordinate(location.latitude, location.longitude)) return false
        if (location.hasAccuracy()) {
            val acc = location.accuracy
            if (!acc.isFinite() || acc <= 0f) return false
        }
        return true
    }

    /**
     * Detects physically impossible GPS teleportation jumps between consecutive fixes
     * (e.g. multipath/cell-tower spikes jumping >= 800 meters in 1–5 seconds at > 150 m/s).
     */
    fun isImpossibleLocationJump(
        previous: Location,
        current: Location,
        maxAllowedSpeedMps: Float = 150f,
        maxJumpWindowMs: Long = 15_000L
    ): Boolean {
        if (!isValidGpsLocation(previous) || !isValidGpsLocation(current)) return true
        val dtMs = current.time - previous.time
        if (dtMs <= 0L || dtMs > maxJumpWindowMs) return false

        val distMeters = distanceBetweenMeters(
            GeoPoint(previous.latitude, previous.longitude),
            GeoPoint(current.latitude, current.longitude)
        )
        val prevAcc = if (previous.hasAccuracy() && previous.accuracy > 0f) previous.accuracy else 15f
        val currAcc = if (current.hasAccuracy() && current.accuracy > 0f) current.accuracy else 15f
        val combinedUncertaintyAllowance = (prevAcc + currAcc).coerceAtLeast(30f).toDouble() + 25.0
        if (distMeters <= combinedUncertaintyAllowance || distMeters < 800.0) return false

        val dtSeconds = (dtMs / 1000.0).coerceAtLeast(0.25)
        val impliedSpeedMps = distMeters / dtSeconds
        return impliedSpeedMps > maxAllowedSpeedMps
    }

    /**
     * Applies lightweight micro-jitter damping for small sub-accuracy fluctuations when stationary
     * while preserving zero lag (`rawPoint` directly) when moving.
     */
    fun smoothGpsPositionForTracking(
        previousSmoothed: GeoPoint?,
        currentRaw: Location,
        speedMps: Float
    ): GeoPoint {
        val rawPoint = GeoPoint(currentRaw.latitude, currentRaw.longitude)
        if (previousSmoothed == null || !isValidGpsCoordinate(previousSmoothed.latitude, previousSmoothed.longitude)) {
            return rawPoint
        }
        val distMeters = distanceBetweenMeters(previousSmoothed, rawPoint)
        val accMeters = if (currentRaw.hasAccuracy() && currentRaw.accuracy > 0f) {
            currentRaw.accuracy.toDouble()
        } else {
            10.0
        }
        val jitterRadius = min(2.5, accMeters * 0.35)
        return if (speedMps < 0.8f && distMeters < jitterRadius) {
            interpolateGeoPoint(previousSmoothed, rawPoint, 0.35f)
        } else {
            rawPoint
        }
    }

    /**
     * Formats a Google Maps-style turn-by-turn instruction card headline using real distance
     * to the upcoming maneuver (e.g., `"In 700 m — Turn Left"`).
     */
    fun formatTurnByTurnCardHeadline(instruction: String, distanceMeters: Double?): String {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isEmpty()) return ""
        if (distanceMeters == null || !distanceMeters.isFinite() || distanceMeters < 0.0) {
            return cleanInstruction
        }
        return if (distanceMeters >= 1000.0) {
            String.format(java.util.Locale.US, "In %.1f km — %s", distanceMeters / 1000.0, cleanInstruction)
        } else {
            "In ${distanceMeters.roundToInt().coerceAtLeast(0)} m — $cleanInstruction"
        }
    }
}



