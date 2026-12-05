package com.example.ui.screens

import android.location.Location
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.network.OverpassElement
import com.example.utils.GeoUtils
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import org.osmdroid.util.GeoPoint
import java.util.Locale

internal fun resolveGoogleMapType(mode: String): MapType {
    return when (mode.trim().uppercase(Locale.US)) {
        "HYBRID" -> MapType.HYBRID
        "NORMAL" -> MapType.NORMAL
        "TERRAIN" -> MapType.TERRAIN
        else -> MapType.SATELLITE
    }
}

@Composable
fun GoogleMapView(
    modifier: Modifier = Modifier,
    location: Location?,
    hasLocationPermission: Boolean,
    isJourneyActive: Boolean,
    originGeoPoint: GeoPoint?,
    destinationGeoPoint: GeoPoint?,
    routePoints: List<GeoPoint>,
    destination: String,
    recenterTrigger: Int,
    zoomInTrigger: Int = 0,
    zoomOutTrigger: Int = 0,
    resetBearingTrigger: Int = 0,
    googleMapTypeMode: String = "SATELLITE",
    safetyPois: List<OverpassElement> = emptyList(),
    navigationBearingDegrees: Float? = null,
    isBearingAvailable: Boolean = false,
    isFollowModeEnabled: Boolean = true,
    onUserManualPan: () -> Unit = {},
    onMapLoaded: () -> Unit = {}
) {
    val context = LocalContext.current
    val navArrowBitmap = remember(context) {
        OsmNavigationMarkerFactory.createNavigationArrowDrawable(context).bitmap
    }
    val gpsDotBitmap = remember(context) {
        OsmNavigationMarkerFactory.createGpsLocationDotDrawable(context).bitmap
    }

    val defaultLatLng = remember(location, originGeoPoint) {
        when {
            location != null -> LatLng(location.latitude, location.longitude)
            originGeoPoint != null -> LatLng(originGeoPoint.latitude, originGeoPoint.longitude)
            else -> LatLng(20.5937, 78.9629)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLatLng, 16f)
    }

    var hasCenteredOnInitialLocation by remember { mutableStateOf(false) }
    var lastRecenterHandled by remember { mutableIntStateOf(0) }
    var lastZoomInHandled by remember { mutableIntStateOf(0) }
    var lastZoomOutHandled by remember { mutableIntStateOf(0) }
    var lastResetBearingHandled by remember { mutableIntStateOf(0) }
    var animatedArrowGeoPoint by remember {
        mutableStateOf(location?.let { GeoPoint(it.latitude, it.longitude) })
    }

    // Detect manual user pan/drag gestures so follow mode pauses gracefully
    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            onUserManualPan()
        }
    }

    // Smoothly interpolate live blue arrow position between GPS fixes without recreating marker
    LaunchedEffect(location?.latitude, location?.longitude) {
        val loc = location ?: return@LaunchedEffect
        val targetPt = GeoPoint(loc.latitude, loc.longitude)
        val startPt = animatedArrowGeoPoint
        if (startPt != null && startPt != targetPt && GeoUtils.distanceBetweenMeters(startPt, targetPt) in 0.5..300.0) {
            val steps = 5
            for (step in 1..steps) {
                val fraction = step.toFloat() / steps.toFloat()
                animatedArrowGeoPoint = GeoUtils.interpolateGeoPoint(startPt, targetPt, fraction)
                if (step < steps) {
                    kotlinx.coroutines.delay(25L)
                }
            }
        } else {
            animatedArrowGeoPoint = targetPt
        }
    }

    // Center camera when first real GPS fix arrives or follow during active journey
    LaunchedEffect(location?.latitude, location?.longitude, isJourneyActive, isFollowModeEnabled) {
        val loc = location ?: return@LaunchedEffect
        val target = LatLng(loc.latitude, loc.longitude)
        if (!hasCenteredOnInitialLocation && routePoints.isEmpty()) {
            hasCenteredOnInitialLocation = true
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(target, 16.5f),
                durationMs = 700
            )
        } else if (isJourneyActive && isFollowModeEnabled) {
            val currentCam = cameraPositionState.position
            val zoomLevel = if (currentCam.zoom < 16.5f) 17.5f else currentCam.zoom
            cameraPositionState.animate(
                update = CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(currentCam)
                        .target(target)
                        .zoom(zoomLevel)
                        .build()
                ),
                durationMs = 500
            )
        }
    }

    // Center camera when user taps Recenter button
    LaunchedEffect(recenterTrigger) {
        if (recenterTrigger > lastRecenterHandled) {
            lastRecenterHandled = recenterTrigger
            val target = location?.let { LatLng(it.latitude, it.longitude) }
                ?: originGeoPoint?.let { LatLng(it.latitude, it.longitude) }
            if (target != null) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(target, 17f),
                    durationMs = 500
                )
            }
        }
    }

    // Handle explicit Zoom In / Zoom Out / Reset Bearing triggers
    LaunchedEffect(zoomInTrigger) {
        if (zoomInTrigger > lastZoomInHandled) {
            lastZoomInHandled = zoomInTrigger
            cameraPositionState.animate(
                update = CameraUpdateFactory.zoomIn(),
                durationMs = 250
            )
        }
    }

    LaunchedEffect(zoomOutTrigger) {
        if (zoomOutTrigger > lastZoomOutHandled) {
            lastZoomOutHandled = zoomOutTrigger
            cameraPositionState.animate(
                update = CameraUpdateFactory.zoomOut(),
                durationMs = 250
            )
        }
    }

    LaunchedEffect(resetBearingTrigger) {
        if (resetBearingTrigger > lastResetBearingHandled) {
            lastResetBearingHandled = resetBearingTrigger
            val cur = cameraPositionState.position
            cameraPositionState.animate(
                update = CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(cur)
                        .bearing(0f)
                        .tilt(0f)
                        .build()
                ),
                durationMs = 400
            )
        }
    }

    // Fit route bounds when a new route is calculated
    LaunchedEffect(routePoints, destinationGeoPoint) {
        if (routePoints.size >= 2 && !isJourneyActive) {
            try {
                val boundsBuilder = LatLngBounds.builder()
                routePoints.forEach { pt ->
                    boundsBuilder.include(LatLng(pt.latitude, pt.longitude))
                }
                originGeoPoint?.let { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
                destinationGeoPoint?.let { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 130),
                    durationMs = 700
                )
            } catch (_: Exception) {
                destinationGeoPoint?.let { dest ->
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newLatLngZoom(LatLng(dest.latitude, dest.longitude), 15f),
                        durationMs = 600
                    )
                }
            }
        } else if (destinationGeoPoint != null && !isJourneyActive) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(
                    LatLng(destinationGeoPoint.latitude, destinationGeoPoint.longitude),
                    15f
                ),
                durationMs = 600
            )
        }
    }

    val resolvedMapType = remember(googleMapTypeMode) {
        resolveGoogleMapType(googleMapTypeMode)
    }

    val mapProperties = remember(hasLocationPermission, resolvedMapType) {
        MapProperties(
            // Use custom directional blue navigation chevron marker instead of default static dot
            isMyLocationEnabled = false,
            mapType = resolvedMapType,
            isBuildingEnabled = true,
            isTrafficEnabled = false
        )
    }

    val uiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            zoomGesturesEnabled = true,
            scrollGesturesEnabled = true,
            tiltGesturesEnabled = true,
            rotationGesturesEnabled = true,
            compassEnabled = true,
            myLocationButtonEnabled = false,
            mapToolbarEnabled = false
        )
    }

    val liveMarkerState = rememberMarkerState()

    GoogleMap(
        modifier = modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = mapProperties,
        uiSettings = uiSettings,
        onMapLoaded = onMapLoaded
    ) {
        // 1. Planned Road Route Polyline (Crisp White Contrast Border + Vibrant Blue Route Line on Satellite)
        if (routePoints.size >= 2) {
            val latLngList = remember(routePoints) {
                routePoints.map { LatLng(it.latitude, it.longitude) }
            }
            Polyline(
                points = latLngList,
                color = Color(0xDDFFFFFF),
                width = 20f,
                geodesic = true,
                zIndex = 5f
            )
            Polyline(
                points = latLngList,
                color = Color(0xFF2979FF),
                width = 14f,
                geodesic = true,
                zIndex = 6f
            )
        }

        // 2. Green Starting Marker
        val effectiveStart = originGeoPoint ?: routePoints.firstOrNull()
        effectiveStart?.let { orig ->
            val origLatLng = LatLng(orig.latitude, orig.longitude)
            Marker(
                state = rememberMarkerState(key = "origin_${orig.latitude}_${orig.longitude}", position = origLatLng),
                title = "From (Starting Location)",
                snippet = "${"%.5f".format(orig.latitude)}, ${"%.5f".format(orig.longitude)}",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
                zIndex = 10f
            )
        }

        // 3. Red Destination Marker
        val effectiveDest = destinationGeoPoint ?: routePoints.lastOrNull()?.takeIf { routePoints.size >= 2 }
        effectiveDest?.let { dest ->
            val destLatLng = LatLng(dest.latitude, dest.longitude)
            Marker(
                state = rememberMarkerState(key = "dest_${dest.latitude}_${dest.longitude}", position = destLatLng),
                title = if (destination.isNotBlank()) "To: $destination" else "Destination",
                snippet = "${"%.5f".format(dest.latitude)}, ${"%.5f".format(dest.longitude)}",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
                zIndex = 11f
            )
        }

        // 4. Live Blue GPS Navigation Arrow & Accuracy Halo Circle
        location?.let { loc ->
            val displayGeo = animatedArrowGeoPoint ?: GeoPoint(loc.latitude, loc.longitude)
            val currentLatLng = LatLng(displayGeo.latitude, displayGeo.longitude)
            liveMarkerState.position = currentLatLng

            val hasValidBearing = isBearingAvailable &&
                navigationBearingDegrees != null &&
                !navigationBearingDegrees.isNaN() &&
                !navigationBearingDegrees.isInfinite() &&
                (!loc.hasAccuracy() || (loc.accuracy > 0f && loc.accuracy <= 40f))

            val markerRotation = if (hasValidBearing) {
                ((navigationBearingDegrees!! % 360f) + 360f) % 360f
            } else {
                0f
            }
            val accuracyStr = if (loc.hasAccuracy()) " (±${loc.accuracy.toInt()}m)" else ""

            if (loc.hasAccuracy() && loc.accuracy > 0f) {
                Circle(
                    center = currentLatLng,
                    radius = loc.accuracy.toDouble().coerceIn(4.0, 200.0),
                    fillColor = Color(0x280EA5E9),
                    strokeColor = Color(0x990284C7),
                    strokeWidth = 2.5f,
                    zIndex = 14f
                )
            }

            Marker(
                state = liveMarkerState,
                title = "Your Live GPS Location$accuracyStr",
                snippet = "Lat: ${"%.5f".format(loc.latitude)}, Lon: ${"%.5f".format(loc.longitude)}",
                anchor = Offset(0.5f, 0.5f),
                rotation = markerRotation,
                // flat = true rotates the arrow in geographic map space without double-rotating against camera bearing
                flat = true,
                icon = BitmapDescriptorFactory.fromBitmap(
                    if (hasValidBearing || isJourneyActive) navArrowBitmap else gpsDotBitmap
                ),
                zIndex = 20f
            )
        }

        // 5. Safety POIs
        safetyPois.forEach { poi ->
            val tags = poi.tags ?: emptyMap()
            val name = tags["name"] ?: tags["amenity"]?.replaceFirstChar { it.uppercase() } ?: "Safety Point"
            Marker(
                state = rememberMarkerState(key = "poi_${poi.lat}_${poi.lon}", position = LatLng(poi.lat, poi.lon)),
                title = name,
                snippet = tags["addr:street"] ?: tags["amenity"] ?: "Safe Zone",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE),
                zIndex = 8f
            )
        }
    }
}
