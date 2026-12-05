package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.network.OverpassElement
import com.example.utils.GeoUtils
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay
import java.io.File
import kotlin.math.abs
import kotlin.math. hypot
import kotlin.math.max
import kotlin.math.min

enum class OsmMapLayer(val label: String) {
    STANDARD_STREETS("Standard Streets (OSM)"),
    HUMANITARIAN("Detailed Roads (HOT)"),
    TOPOGRAPHIC("Topographic (OpenTopoMap)")
}

object OsmNavigationMarkerFactory {
    const val ROUTE_CASING_COLOR_HEX = "#1D4ED8"
    const val ROUTE_BLUE_COLOR_HEX = "#2563EB"
    const val START_MARKER_ID = "start_marker"
    const val DESTINATION_MARKER_ID = "destination_marker"
    const val GPS_MARKER_ID = "gps_navigation_marker"
    const val ROUTE_BORDER_ID = "route_polyline_border"
    const val ROUTE_MAIN_ID = "route_polyline_blue"

    /**
     * Creates a directional Google Maps-like navigation arrow/chevron drawable (pointing North at 0° rotation)
     * with a crisp white outer border, soft halo, and vibrant navigation blue fill that is visually distinct
     * from the route polyline.
     */
    fun createNavigationArrowDrawable(context: Context): BitmapDrawable {
        val sizePx = 76
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f

        // Soft outer navigation halo circle
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(64, 14, 165, 233)
        }
        canvas.drawCircle(cx, cy, sizePx * 0.45f, glowPaint)

        // Chevron arrow path pointing straight up (North = 0 degrees)
        val arrowPath = Path().apply {
            moveTo(cx, sizePx * 0.09f) // Top tip
            lineTo(sizePx * 0.82f, sizePx * 0.82f) // Bottom right wing
            lineTo(cx, sizePx * 0.64f) // Inner notch
            lineTo(sizePx * 0.18f, sizePx * 0.82f) // Bottom left wing
            close()
        }

        // Crisp white halo border so the arrow stands out on top of the blue route polyline
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.WHITE
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#0284C7")
        }
        // Subtle right-wing shading for 3D navigation chevron contrast
        val rightWingPath = Path().apply {
            moveTo(cx, sizePx * 0.09f)
            lineTo(sizePx * 0.82f, sizePx * 0.82f)
            lineTo(cx, sizePx * 0.64f)
            close()
        }
        val rightWingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#0369A1")
        }

        canvas.drawPath(arrowPath, borderPaint)
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(rightWingPath, rightWingPaint)
        return BitmapDrawable(context.resources, bitmap)
    }

    /**
     * Creates a circular GPS position dot drawable used as a fallback indicator.
     */
    fun createGpsLocationDotDrawable(context: Context): BitmapDrawable {
        val sizePx = 56
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(65, 59, 130, 246)
        }
        val whiteRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        val blueCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#2563EB")
        }

        canvas.drawCircle(cx, cy, sizePx * 0.45f, haloPaint)
        canvas.drawCircle(cx, cy, sizePx * 0.30f, whiteRingPaint)
        canvas.drawCircle(cx, cy, sizePx * 0.21f, blueCorePaint)
        return BitmapDrawable(context.resources, bitmap)
    }
}

/**
 * Smoothly interpolates the live GPS navigation arrow marker on [mapView] between
 * [fromPoint]/[fromBearingDegrees] and [toPoint]/[toBearingDegrees] for [fraction] in `0f..1f`.
 */
internal fun interpolateOsmGpsMarker(
    mapView: MapView,
    fromPoint: GeoPoint,
    toPoint: GeoPoint,
    fromBearingDegrees: Float?,
    toBearingDegrees: Float?,
    isBearingAvailable: Boolean,
    fraction: Float
): Marker? {
    val gpsMarker = mapView.overlays
        .filterIsInstance<Marker>()
        .firstOrNull { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
        ?: return null

    val clamped = fraction.coerceIn(0f, 1f)
    val interpolatedPoint = GeoUtils.interpolateGeoPoint(fromPoint, toPoint, clamped)
    gpsMarker.position = interpolatedPoint

    if (isBearingAvailable && toBearingDegrees != null && !toBearingDegrees.isNaN()) {
        val startBearing = if (fromBearingDegrees != null && !fromBearingDegrees.isNaN()) {
            fromBearingDegrees
        } else {
            toBearingDegrees
        }
        val interpolatedBearing = GeoUtils.interpolateBearingDegrees(startBearing, toBearingDegrees, clamped)
        gpsMarker.isFlat = true
        gpsMarker.rotation = -interpolatedBearing
        gpsMarker.subDescription = "Bearing: ${interpolatedBearing.toInt()}°"
    } else {
        gpsMarker.isFlat = true
        gpsMarker.rotation = 0f
        gpsMarker.subDescription = "Bearing unavailable"
    }
    mapView.invalidate()
    return gpsMarker
}

/**
 * Updates the existing live blue GPS navigation arrow's heading in-place on [mapView] immediately
 * without clearing or rebuilding the map overlays.
 *
 * Uses `isFlat = true` so the arrow rotates relative to the map's North and automatically accounts
 * for map camera rotation (`mapView.mapOrientation`) without double rotation.
 */
internal fun updateOsmGpsMarkerHeadingInPlace(
    mapView: MapView,
    navigationBearingDegrees: Float?,
    isBearingAvailable: Boolean,
    location: Location? = null
): Marker? {
    val gpsMarker = mapView.overlays
        .filterIsInstance<Marker>()
        .firstOrNull { it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
        ?: return null

    if (location != null) {
        gpsMarker.position = GeoPoint(location.latitude, location.longitude)
    }

    val hasValidBearing = isBearingAvailable &&
        navigationBearingDegrees != null &&
        !navigationBearingDegrees.isNaN() &&
        (location == null || !location.hasAccuracy() || (location.accuracy > 0f && location.accuracy <= 40f))

    gpsMarker.isFlat = true
    if (hasValidBearing) {
        val normalizedBearing = ((navigationBearingDegrees!! % 360f) + 360f) % 360f
        gpsMarker.rotation = -normalizedBearing
        gpsMarker.subDescription = "Bearing: ${normalizedBearing.toInt()}°"
    } else {
        gpsMarker.rotation = 0f
        gpsMarker.subDescription = "Bearing unavailable"
    }
    mapView.invalidate()
    return gpsMarker
}

/**
 * Populates [mapView] overlays for the active route polyline, start marker, destination marker,
 * live GPS navigation pointer/marker, and safety POIs.
 */
internal fun populateOsmMapOverlays(
    context: Context,
    mapView: MapView,
    location: Location?,
    originGeoPoint: GeoPoint?,
    destinationGeoPoint: GeoPoint?,
    routePoints: List<GeoPoint>,
    destinationName: String,
    navigationBearingDegrees: Float?,
    isBearingAvailable: Boolean,
    safetyPois: List<OverpassElement> = emptyList(),
    arrowDrawable: BitmapDrawable? = null,
    dotDrawable: BitmapDrawable? = null
) {
    val rotationOverlay = mapView.overlays.filterIsInstance<RotationGestureOverlay>().firstOrNull()
    mapView.overlays.clear()
    if (rotationOverlay != null) {
        mapView.overlays.add(rotationOverlay)
    }

    // 1. Real Road Route Blue Polyline (Casing + vibrant Google Maps-style blue stroke)
    if (routePoints.size >= 2) {
        val borderLine = Polyline(mapView).apply {
            id = OsmNavigationMarkerFactory.ROUTE_BORDER_ID
            setPoints(routePoints)
            outlinePaint.color = Color.parseColor(OsmNavigationMarkerFactory.ROUTE_CASING_COLOR_HEX)
            outlinePaint.strokeWidth = 22f
            outlinePaint.isAntiAlias = true
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
        }
        val mainBlueLine = Polyline(mapView).apply {
            id = OsmNavigationMarkerFactory.ROUTE_MAIN_ID
            setPoints(routePoints)
            outlinePaint.color = Color.parseColor(OsmNavigationMarkerFactory.ROUTE_BLUE_COLOR_HEX)
            outlinePaint.strokeWidth = 14f
            outlinePaint.isAntiAlias = true
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
        }
        mapView.overlays.add(borderLine)
        mapView.overlays.add(mainBlueLine)
    }

    // 2. Start Marker for the selected Origin
    originGeoPoint?.let { orig ->
        val origMarker = Marker(mapView).apply {
            id = OsmNavigationMarkerFactory.START_MARKER_ID
            position = orig
            title = "Starting Point"
            snippet = "Lat: ${"%.5f".format(orig.latitude)}, Lon: ${"%.5f".format(orig.longitude)}"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            val iconDrawable = ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()
            iconDrawable?.setTint(Color.parseColor("#10B981"))
            icon = iconDrawable
        }
        mapView.overlays.add(origMarker)
    }

    // 3. Destination Marker for the selected Destination
    destinationGeoPoint?.let { dest ->
        val destMarker = Marker(mapView).apply {
            id = OsmNavigationMarkerFactory.DESTINATION_MARKER_ID
            position = dest
            title = destinationName.ifEmpty { "Destination" }
            snippet = "Lat: ${"%.5f".format(dest.latitude)}, Lon: ${"%.5f".format(dest.longitude)}"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            val destIcon = ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()
            destIcon?.setTint(Color.parseColor("#EF4444"))
            icon = destIcon
        }
        mapView.overlays.add(destMarker)
    }

    // 4. Live Blue GPS Navigation Arrow Marker & Accuracy Circle
    location?.let { loc ->
        val geoPoint = GeoPoint(loc.latitude, loc.longitude)

        if (loc.hasAccuracy() && loc.accuracy > 0f && loc.accuracy < 1000f) {
            try {
                val circlePoints = Polygon.pointsAsCircle(geoPoint, loc.accuracy.toDouble())
                val accuracyCircle = Polygon(mapView).apply {
                    points = circlePoints
                    fillPaint.color = Color.argb(38, 14, 165, 233)
                    outlinePaint.color = Color.argb(135, 14, 165, 233)
                    outlinePaint.strokeWidth = 2.5f
                }
                mapView.overlays.add(accuracyCircle)
            } catch (_: Exception) {}
        }

        val hasValidBearing = isBearingAvailable &&
            navigationBearingDegrees != null &&
            !navigationBearingDegrees.isNaN() &&
            (!loc.hasAccuracy() || (loc.accuracy > 0f && loc.accuracy <= 40f))

        val gpsMarker = Marker(mapView).apply {
            id = OsmNavigationMarkerFactory.GPS_MARKER_ID
            position = geoPoint
            val accStr = if (loc.hasAccuracy()) " (±${loc.accuracy.toInt()}m)" else ""
            title = "Your Live GPS Location$accStr"
            snippet = "${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)}"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            isFlat = true
            icon = arrowDrawable ?: OsmNavigationMarkerFactory.createNavigationArrowDrawable(context)
            if (hasValidBearing) {
                val normalizedBearing = ((navigationBearingDegrees!! % 360f) + 360f) % 360f
                // OSMDroid Marker rotation is counter-clockwise in degrees; negate clockwise azimuth.
                // With isFlat = true, OSMDroid rotates the arrow with the map canvas without double rotation.
                rotation = -normalizedBearing
                subDescription = "Bearing: ${normalizedBearing.toInt()}°"
            } else {
                rotation = 0f
                subDescription = "Bearing unavailable"
            }
        }
        mapView.overlays.add(gpsMarker)
    }

    // 5. Safety POIs
    safetyPois.forEach { poi ->
        val tags = poi.tags ?: emptyMap()
        val name = tags["name"] ?: tags["amenity"]?.replaceFirstChar { it.uppercase() } ?: "Safety Point"
        val poiMarker = Marker(mapView).apply {
            position = GeoPoint(poi.lat, poi.lon)
            title = name
            snippet = tags["addr:street"] ?: tags["amenity"]
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        mapView.overlays.add(poiMarker)
    }

    // 6. Mandatory OpenStreetMap Attribution Overlay
    val copyrightOverlay = CopyrightOverlay(context).apply {
        setTextColor(Color.DKGRAY)
    }
    mapView.overlays.add(copyrightOverlay)
}

internal fun computePaddedRouteBoundingBox(
    routePoints: List<GeoPoint>,
    originGeoPoint: GeoPoint? = null,
    destinationGeoPoint: GeoPoint? = null
): BoundingBox? {
    val allPoints = buildList {
        addAll(routePoints)
        if (originGeoPoint != null) add(originGeoPoint)
        if (destinationGeoPoint != null) add(destinationGeoPoint)
    }
    if (allPoints.isEmpty()) return null

    var minLat = Double.POSITIVE_INFINITY
    var maxLat = Double.NEGATIVE_INFINITY
    var minLon = Double.POSITIVE_INFINITY
    var maxLon = Double.NEGATIVE_INFINITY

    for (pt in allPoints) {
        minLat = min(minLat, pt.latitude)
        maxLat = max(maxLat, pt.latitude)
        minLon = min(minLon, pt.longitude)
        maxLon = max(maxLon, pt.longitude)
    }

    val latSpan = max(maxLat - minLat, 0.0025)
    val lonSpan = max(maxLon - minLon, 0.0025)
    val padLat = latSpan * 0.15
    val padLon = lonSpan * 0.15

    return BoundingBox(
        (maxLat + padLat).coerceIn(-85.0, 85.0),
        (maxLon + padLon).coerceIn(-179.9, 179.9),
        (minLat - padLat).coerceIn(-85.0, 85.0),
        (minLon - padLon).coerceIn(-179.9, 179.9)
    )
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMapView(
    modifier: Modifier = Modifier,
    location: Location?,
    isJourneyActive: Boolean,
    originGeoPoint: GeoPoint?,
    destinationGeoPoint: GeoPoint?,
    routePoints: List<GeoPoint>,
    destination: String,
    recenterTrigger: Int,
    zoomInTrigger: Int = 0,
    zoomOutTrigger: Int = 0,
    resetBearingTrigger: Int = 0,
    mapLayer: OsmMapLayer = OsmMapLayer.STANDARD_STREETS,
    safetyPois: List<OverpassElement> = emptyList(),
    navigationBearingDegrees: Float? = null,
    isBearingAvailable: Boolean = false,
    isFollowModeEnabled: Boolean = true,
    onUserManualPan: () -> Unit = {},
    onMapReady: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        val osmConfig = Configuration.getInstance()
        osmConfig.load(context, context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE))
        osmConfig.userAgentValue = "${context.packageName}/1.0 (ShadowShield Personal Safety Android App)"
        val basePath = File(context.cacheDir, "osmdroid").apply { mkdirs() }
        val tileCache = File(basePath, "tiles").apply { mkdirs() }
        osmConfig.osmdroidBasePath = basePath
        osmConfig.osmdroidTileCache = tileCache
        true
    }

    val navArrowDrawable = remember(context) { OsmNavigationMarkerFactory.createNavigationArrowDrawable(context) }
    val gpsDotDrawable = remember(context) { OsmNavigationMarkerFactory.createGpsLocationDotDrawable(context) }
    val touchSlopPx = remember(context) { ViewConfiguration.get(context).scaledTouchSlop * 1.5f }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var hasCenteredOnFirstLocation by remember { mutableStateOf(false) }
    var lastRecenterHandled by remember { mutableIntStateOf(0) }
    var lastZoomInHandled by remember { mutableIntStateOf(0) }
    var lastZoomOutHandled by remember { mutableIntStateOf(0) }
    var lastResetBearingHandled by remember { mutableIntStateOf(0) }
    var lastFittedRouteHash by remember { mutableIntStateOf(0) }
    var lastFollowedGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var lastLayerApplied by remember { mutableStateOf<OsmMapLayer?>(null) }
    var previousAnimatedGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var previousAnimatedBearing by remember { mutableStateOf<Float?>(null) }
    var lastStructuralOverlayHash by remember { mutableIntStateOf(0) }
    val currentBearingState by rememberUpdatedState(navigationBearingDegrees)
    val currentBearingAvailableState by rememberUpdatedState(isBearingAvailable)

    // Near-real-time rotation: update the blue arrow marker heading immediately on sensor updates without waiting for GPS
    LaunchedEffect(navigationBearingDegrees, isBearingAvailable, mapViewRef) {
        val mapView = mapViewRef ?: return@LaunchedEffect
        updateOsmGpsMarkerHeadingInPlace(
            mapView = mapView,
            navigationBearingDegrees = navigationBearingDegrees,
            isBearingAvailable = isBearingAvailable,
            location = null
        )
        if (isBearingAvailable && navigationBearingDegrees != null && !navigationBearingDegrees.isNaN()) {
            previousAnimatedBearing = navigationBearingDegrees
        }
    }

    // Smoothly interpolate geographic position of the live blue navigation arrow between GPS fixes
    LaunchedEffect(location?.latitude, location?.longitude, mapViewRef) {
        val mapView = mapViewRef ?: return@LaunchedEffect
        val loc = location ?: return@LaunchedEffect
        val targetPoint = GeoPoint(loc.latitude, loc.longitude)
        val startPoint = previousAnimatedGeoPoint
        val startBearing = previousAnimatedBearing

        val hasValidTargetBearing = currentBearingAvailableState &&
            currentBearingState != null &&
            !currentBearingState!!.isNaN() &&
            (!loc.hasAccuracy() || (loc.accuracy > 0f && loc.accuracy <= 40f))

        if (startPoint != null && startPoint != targetPoint && GeoUtils.distanceBetweenMeters(startPoint, targetPoint) >= 0.5) {
            val steps = 5
            for (step in 1..steps) {
                val fraction = step.toFloat() / steps.toFloat()
                interpolateOsmGpsMarker(
                    mapView = mapView,
                    fromPoint = startPoint,
                    toPoint = targetPoint,
                    fromBearingDegrees = startBearing,
                    toBearingDegrees = currentBearingState,
                    isBearingAvailable = hasValidTargetBearing,
                    fraction = fraction
                )
                if (step < steps) {
                    kotlinx.coroutines.delay(25L)
                }
            }
        }
        previousAnimatedGeoPoint = targetPoint
        if (hasValidTargetBearing) {
            previousAnimatedBearing = currentBearingState
        }
    }

    DisposableEffect(lifecycleOwner, mapViewRef) {
        val mapView = mapViewRef
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView?.onPause()
        }
    }

    val hotTileSource = remember {
        object : OnlineTileSourceBase(
            "HumanitarianOSM",
            0,
            19,
            256,
            ".png",
            arrayOf(
                "https://a.tile.openstreetmap.fr/hot/",
                "https://b.tile.openstreetmap.fr/hot/"
            ),
            "© OpenStreetMap contributors, Tiles style by Humanitarian OpenStreetMap Team"
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                return baseUrl + org.osmdroid.util.MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    org.osmdroid.util.MapTileIndex.getX(pMapTileIndex) + "/" +
                    org.osmdroid.util.MapTileIndex.getY(pMapTileIndex) + mImageFilenameEnding
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            var downX = 0f
            var downY = 0f
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                isTilesScaledToDpi = true
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = 3.0
                maxZoomLevel = 20.0
                controller.setZoom(15.5)
                controller.setCenter(GeoPoint(20.5937, 78.9629))

                val rotationOverlay = RotationGestureOverlay(this).apply {
                    isEnabled = true
                }
                overlays.add(rotationOverlay)

                // Detect manual user pan/zoom gestures so follow mode pauses gracefully
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            downY = event.y
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dist = hypot(event.x - downX, event.y - downY)
                            if (dist > touchSlopPx) {
                                onUserManualPan()
                            }
                        }
                    }
                    false
                }

                onResume()
                mapViewRef = this
                onMapReady()
            }
        },
        update = { mapView ->
            // 1. Apply map layer tile source only when changed
            if (lastLayerApplied != mapLayer) {
                lastLayerApplied = mapLayer
                when (mapLayer) {
                    OsmMapLayer.STANDARD_STREETS -> mapView.setTileSource(TileSourceFactory.MAPNIK)
                    OsmMapLayer.HUMANITARIAN -> mapView.setTileSource(hotTileSource)
                    OsmMapLayer.TOPOGRAPHIC -> mapView.setTileSource(TileSourceFactory.OpenTopo)
                }
            }

            // 2. Handle explicit zoom and compass bearing reset buttons
            if (zoomInTrigger > lastZoomInHandled) {
                lastZoomInHandled = zoomInTrigger
                mapView.controller.zoomIn()
            }
            if (zoomOutTrigger > lastZoomOutHandled) {
                lastZoomOutHandled = zoomOutTrigger
                mapView.controller.zoomOut()
            }
            if (resetBearingTrigger > lastResetBearingHandled) {
                lastResetBearingHandled = resetBearingTrigger
                mapView.mapOrientation = 0f
            }

            // 3. Populate route polyline, start/destination markers, and GPS navigation pointer
            // Avoid rebuilding all overlays when only the orientation sensor heading changes
            val structuralHash = java.util.Objects.hash(
                location?.latitude,
                location?.longitude,
                location?.accuracy,
                originGeoPoint,
                destinationGeoPoint,
                routePoints,
                destination,
                safetyPois
            )
            val hasGpsMarkerAlready = mapView.overlays.any { it is Marker && it.id == OsmNavigationMarkerFactory.GPS_MARKER_ID }
            if (structuralHash != lastStructuralOverlayHash || (location != null && !hasGpsMarkerAlready)) {
                lastStructuralOverlayHash = structuralHash
                populateOsmMapOverlays(
                    context = context,
                    mapView = mapView,
                    location = location,
                    originGeoPoint = originGeoPoint,
                    destinationGeoPoint = destinationGeoPoint,
                    routePoints = routePoints,
                    destinationName = destination,
                    navigationBearingDegrees = navigationBearingDegrees,
                    isBearingAvailable = isBearingAvailable,
                    safetyPois = safetyPois,
                    arrowDrawable = navArrowDrawable,
                    dotDrawable = gpsDotDrawable
                )
            } else {
                updateOsmGpsMarkerHeadingInPlace(
                    mapView = mapView,
                    navigationBearingDegrees = navigationBearingDegrees,
                    isBearingAvailable = isBearingAvailable,
                    location = location
                )
            }

            // 4. Fit camera to the entire route when a new route is calculated
            val routeHash = if (routePoints.size >= 2) routePoints.hashCode() else 0
            var didFitRouteThisFrame = false
            if (routePoints.size >= 2 && routeHash != lastFittedRouteHash) {
                lastFittedRouteHash = routeHash
                didFitRouteThisFrame = true
                val box = computePaddedRouteBoundingBox(routePoints, originGeoPoint, destinationGeoPoint)
                if (box != null) {
                    val centerPt = GeoPoint(box.centerLatitude, box.centerLongitude)
                    mapView.controller.setCenter(centerPt)
                    mapView.post {
                        try {
                            mapView.zoomToBoundingBox(box, true, 100)
                        } catch (_: Exception) {
                            mapView.controller.animateTo(centerPt, 14.5, 500L)
                        }
                    }
                }
            } else if (routePoints.isEmpty()) {
                lastFittedRouteHash = 0
            }

            // 5. Camera Recenter & Active Journey Map-Following Mode
            if (recenterTrigger > lastRecenterHandled) {
                lastRecenterHandled = recenterTrigger
                val target = location?.let { GeoPoint(it.latitude, it.longitude) } ?: originGeoPoint
                if (target != null) {
                    lastFollowedGeoPoint = target
                    mapView.controller.setCenter(target)
                    mapView.controller.animateTo(target, 17.0, 500L)
                }
            } else if (!didFitRouteThisFrame) {
                location?.let { loc ->
                    val geoPoint = GeoPoint(loc.latitude, loc.longitude)
                    if (!hasCenteredOnFirstLocation && routePoints.isEmpty()) {
                        hasCenteredOnFirstLocation = true
                        lastFollowedGeoPoint = geoPoint
                        mapView.controller.setCenter(geoPoint)
                        mapView.controller.animateTo(geoPoint, 16.5, 600L)
                    } else if (isJourneyActive && isFollowModeEnabled) {
                        val prevFollowed = lastFollowedGeoPoint
                        val movedMeters = if (prevFollowed != null) {
                            GeoUtils.distanceBetweenMeters(prevFollowed, geoPoint)
                        } else {
                            Double.POSITIVE_INFINITY
                        }
                        if (movedMeters >= 1.5) {
                            lastFollowedGeoPoint = geoPoint
                            mapView.controller.animateTo(geoPoint)
                        }
                    }
                }
            }

            mapView.invalidate()
        }
    )
}
