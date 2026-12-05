package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay

val DeepNavy = Color(0xFF0F172A)
val SoftTeal = Color(0xFF10B981)
val TextMuted = Color(0xFF94A3B8)
val WarmAmber = Color(0xFFF59E0B)
val NavyPanel = Color(0xFF1E293B)

@Composable
fun SafeRouteScreen(
    navController: androidx.navigation.NavHostController,
    mainViewModel: MainViewModel
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val location by mainViewModel.currentLocation.collectAsStateWithLifecycle()
    val currentSpeed by mainViewModel.currentSpeed.collectAsStateWithLifecycle()
    val averageSpeed by mainViewModel.averageSpeed.collectAsStateWithLifecycle()
    val maxSpeed by mainViewModel.maxSpeed.collectAsStateWithLifecycle()
    val locationAccuracy by mainViewModel.locationAccuracy.collectAsStateWithLifecycle()
    val isSpeedReliable by mainViewModel.isSpeedReliable.collectAsStateWithLifecycle()
    val gpsStatusText by mainViewModel.gpsStatusText.collectAsStateWithLifecycle()
    val isLocationServicesEnabled by mainViewModel.isLocationServicesEnabled.collectAsStateWithLifecycle()
    val overspeedThresholdKmh by mainViewModel.overspeedThresholdKmh.collectAsStateWithLifecycle()
    val isOverspeedWarning by mainViewModel.isOverspeedWarning.collectAsStateWithLifecycle()
    val routingProviderStatus by mainViewModel.routingProviderStatus.collectAsStateWithLifecycle()
    val isRouteLoading by mainViewModel.isRouteLoading.collectAsStateWithLifecycle()
    val isSearchingOrigin by mainViewModel.isSearchingOrigin.collectAsStateWithLifecycle()
    val isSearchingDest by mainViewModel.isSearchingDest.collectAsStateWithLifecycle()
    val apiErrorMessage by mainViewModel.apiErrorMessage.collectAsStateWithLifecycle()
    val travelMode by mainViewModel.travelMode.collectAsStateWithLifecycle()

    val isJourneyActive by mainViewModel.isJourneyActive.collectAsStateWithLifecycle()
    val destinationName by mainViewModel.destination.collectAsStateWithLifecycle()
    val originName by mainViewModel.origin.collectAsStateWithLifecycle()
    val destinationGeoPoint by mainViewModel.destinationGeoPoint.collectAsStateWithLifecycle()
    val originGeoPoint by mainViewModel.originGeoPoint.collectAsStateWithLifecycle()
    val routePoints by mainViewModel.routePoints.collectAsStateWithLifecycle()
    val routeEta by mainViewModel.routeEta.collectAsStateWithLifecycle()
    val routeDistance by mainViewModel.routeDistance.collectAsStateWithLifecycle()
    val totalJourneyDistance by mainViewModel.totalJourneyDistance.collectAsStateWithLifecycle()
    val directDistanceKm by mainViewModel.directDistanceKm.collectAsStateWithLifecycle()
    val distanceTravelled by mainViewModel.distanceTravelled.collectAsStateWithLifecycle()
    val journeyTimeSeconds by mainViewModel.journeyTimeSeconds.collectAsStateWithLifecycle()
    val isLocationOnlyMode by mainViewModel.isLocationOnlyMode.collectAsStateWithLifecycle()
    val routeStepText by mainViewModel.routeStepText.collectAsStateWithLifecycle()
    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsStateWithLifecycle()
    val safetyLevel by mainViewModel.safetyLevel.collectAsStateWithLifecycle()
    val safetyPois by mainViewModel.safetyPois.collectAsStateWithLifecycle()
    val showDeviationWarning by mainViewModel.showDeviationWarning.collectAsStateWithLifecycle()
    val deviationThresholdMeters by mainViewModel.deviationThresholdMeters.collectAsStateWithLifecycle()
    val showMovementPrompt by mainViewModel.showMovementPrompt.collectAsStateWithLifecycle()

    val emergencyBrakingEnabled by mainViewModel.emergencyBrakingEnabled.collectAsStateWithLifecycle()
    val activeBrakingIncident by mainViewModel.activeBrakingIncident.collectAsStateWithLifecycle()
    val brakingAlertRemainingSeconds by mainViewModel.brakingAlertRemainingSeconds.collectAsStateWithLifecycle()
    val lastSosDispatchStatus by mainViewModel.lastSosDispatchStatus.collectAsStateWithLifecycle()

    val originSearchResults by mainViewModel.originSearchResults.collectAsStateWithLifecycle()
    val placesSearchResults by mainViewModel.placesSearchResults.collectAsStateWithLifecycle()

    val navigationBearingDegrees by mainViewModel.navigationBearingDegrees.collectAsStateWithLifecycle()
    val isBearingAvailable by mainViewModel.isBearingAvailable.collectAsStateWithLifecycle()
    val bearingStatusText by mainViewModel.bearingStatusText.collectAsStateWithLifecycle()
    val isMapFollowModeEnabled by mainViewModel.isMapFollowModeEnabled.collectAsStateWithLifecycle()
    val remainingRoadDistanceKm by mainViewModel.remainingRoadDistanceKm.collectAsStateWithLifecycle()
    val routeDeviationStatusText by mainViewModel.routeDeviationStatusText.collectAsStateWithLifecycle()
    val navigationTrackingStatusText by mainViewModel.navigationTrackingStatusText.collectAsStateWithLifecycle()

    val routingProviderName by mainViewModel.routingProviderName.collectAsStateWithLifecycle()
    val routingProfileUsed by mainViewModel.routingProfileUsed.collectAsStateWithLifecycle()
    val routeCalculationStatus by mainViewModel.routeCalculationStatus.collectAsStateWithLifecycle()
    val isRouteEtaValid by mainViewModel.isRouteEtaValid.collectAsStateWithLifecycle()

    val stationarySafetyCheckEnabled by mainViewModel.stationarySafetyCheckEnabled.collectAsStateWithLifecycle()
    val stationarySafetyState by mainViewModel.stationarySafetyState.collectAsStateWithLifecycle()
    val stationaryThresholdSeconds by mainViewModel.stationaryThresholdSeconds.collectAsStateWithLifecycle()
    val stationaryAlertRemainingSeconds by mainViewModel.stationaryAlertRemainingSeconds.collectAsStateWithLifecycle()
    val stationaryIncidentId by mainViewModel.stationaryIncidentId.collectAsStateWithLifecycle()

    val isVoiceGuidanceEnabled by mainViewModel.isVoiceGuidanceEnabled.collectAsStateWithLifecycle()
    val isVoiceMuted by mainViewModel.isVoiceMuted.collectAsStateWithLifecycle()
    val voiceGuidanceStatusText by mainViewModel.voiceGuidanceStatusText.collectAsStateWithLifecycle()

    val gpsAccuracyStatusLabel by mainViewModel.gpsAccuracyStatusLabel.collectAsStateWithLifecycle()
    val isGpsSignalWeakWarning by mainViewModel.isGpsSignalWeakWarning.collectAsStateWithLifecycle()
    val googleMapTypeMode by mainViewModel.googleMapTypeMode.collectAsStateWithLifecycle()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasLocationPermission = granted
        if (granted) {
            mainViewModel.startLocationUpdates()
        }
    }

    LaunchedEffect(Unit) {
        mainViewModel.checkLocationServicesEnabled()
        mainViewModel.startOrientationSensorTracking()
        if (hasLocationPermission) {
            mainViewModel.startLocationUpdates()
        }
    }

    DisposableEffect(lifecycleOwner, hasLocationPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mainViewModel.startOrientationSensorTracking()
                    if (hasLocationPermission) {
                        mainViewModel.startLocationUpdates()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (!mainViewModel.isJourneyActive.value) {
                        mainViewModel.stopOrientationSensorTracking()
                        mainViewModel.stopLocationUpdates()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Stop foreground UI location and orientation sensor polling if no active journey is running to conserve battery
            if (!mainViewModel.isJourneyActive.value) {
                mainViewModel.stopOrientationSensorTracking()
                mainViewModel.stopLocationUpdates()
            }
        }
    }

    var searchOriginQuery by remember { mutableStateOf("") }
    var searchDestQuery by remember { mutableStateOf("") }
    var showOriginField by remember { mutableStateOf(true) }
    var showOriginResults by remember { mutableStateOf(false) }
    var showDestResults by remember { mutableStateOf(false) }

    val isMapsKeyConfigured = remember { mainViewModel.isMapsApiKeyConfigured() }

    var recenterTrigger by remember { mutableIntStateOf(0) }
    var zoomInTrigger by remember { mutableIntStateOf(0) }
    var zoomOutTrigger by remember { mutableIntStateOf(0) }
    var resetBearingTrigger by remember { mutableIntStateOf(0) }
    var selectedMapLayer by remember { mutableStateOf(OsmMapLayer.STANDARD_STREETS) }
    var useGoogleMapEngine by remember { mutableStateOf(isMapsKeyConfigured) }
    var showLayerMenu by remember { mutableStateOf(false) }
    var isBottomSheetExpanded by remember { mutableStateOf(true) }
    var isRouteFormExpanded by remember { mutableStateOf(true) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var showSosConfirmDialog by remember { mutableStateOf(false) }

    // Automatically transition to Navigation-First full-screen map layout when journey starts
    LaunchedEffect(isJourneyActive) {
        if (isJourneyActive) {
            isRouteFormExpanded = false
            isBottomSheetExpanded = false
            showOriginResults = false
            showDestResults = false
        } else {
            isRouteFormExpanded = true
            isBottomSheetExpanded = true
        }
    }

    LaunchedEffect(originName) {
        searchOriginQuery = originName
    }

    LaunchedEffect(destinationName) {
        searchDestQuery = destinationName
    }

    LaunchedEffect(searchOriginQuery) {
        if (searchOriginQuery.isNotEmpty() && searchOriginQuery != originName && searchOriginQuery.length >= 3) {
            delay(450)
            mainViewModel.searchOriginPlaces(searchOriginQuery)
            showOriginResults = true
        } else {
            showOriginResults = false
        }
    }

    LaunchedEffect(searchDestQuery) {
        if (searchDestQuery.isNotEmpty() && searchDestQuery != destinationName && searchDestQuery.length >= 3) {
            delay(450)
            mainViewModel.searchPlaces(searchDestQuery)
            showDestResults = true
        } else {
            showDestResults = false
        }
    }

    // Straight-line direct distance vs road route distance (never conflated)
    val straightLineDistText = remember(directDistanceKm, location, originGeoPoint, destinationGeoPoint) {
        if (directDistanceKm > 0.0) {
            "%.2f km direct".format(directDistanceKm)
        } else {
            val startLat = originGeoPoint?.latitude ?: location?.latitude
            val startLon = originGeoPoint?.longitude ?: location?.longitude
            val dest = destinationGeoPoint
            if (startLat != null && startLon != null && dest != null) {
                val res = FloatArray(1)
                android.location.Location.distanceBetween(startLat, startLon, dest.latitude, dest.longitude, res)
                "%.2f km direct".format(res[0] / 1000f)
            } else {
                null
            }
        }
    }

    val hasValidRoadRoute = destinationGeoPoint != null && routePoints.size >= 2 && totalJourneyDistance > 0.0
    val canStartJourneyNow = isJourneyActive || hasValidRoadRoute || (isLocationOnlyMode && location != null)

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepNavy)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.size(48.dp).testTag("safe_walk_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text("Safe Walk & Speed", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = gpsAccuracyStatusLabel,
                                color = when (gpsAccuracyStatusLabel) {
                                    "Good GPS signal" -> SoftTeal
                                    "Moderate GPS signal" -> Color(0xFF38BDF8)
                                    else -> WarmAmber
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("gps_accuracy_status_badge")
                            )
                            locationAccuracy?.let { acc ->
                                Text(
                                    text = " (±${acc.toInt()}m)",
                                    color = if (acc <= 40f) SoftTeal else WarmAmber,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Emergency Braking >= 60 km/h Quick Toggle Chip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (emergencyBrakingEnabled) Color(0xFF064E3B) else Color(0xFF1E293B))
                            .border(
                                1.dp,
                                if (emergencyBrakingEnabled) SoftTeal else Color(0xFF334155),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { mainViewModel.setEmergencyBrakingEnabled(!emergencyBrakingEnabled) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("emergency_braking_toggle_chip")
                    ) {
                        Icon(
                            Icons.Default.CarCrash,
                            contentDescription = "Toggle Emergency Braking SOS",
                            tint = if (emergencyBrakingEnabled) SoftTeal else TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (emergencyBrakingEnabled) "Brake SOS ≥60" else "Brake SOS Off",
                            color = if (emergencyBrakingEnabled) SoftTeal else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = { mainViewModel.toggleVoiceGuidanceMute() },
                        modifier = Modifier.size(44.dp).testTag("voice_guidance_toggle_button")
                    ) {
                        val isVoiceActive = isVoiceGuidanceEnabled && !isVoiceMuted
                        Icon(
                            if (isVoiceActive) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (isVoiceActive) "Mute Voice Navigation" else "Unmute Voice Navigation",
                            tint = if (isVoiceActive) SoftTeal else TextMuted
                        )
                    }

                    IconButton(
                        onClick = { showThresholdDialog = true },
                        modifier = Modifier.size(44.dp).testTag("speed_limit_config_button")
                    ) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = "Configure Overspeed Warning",
                            tint = if (isOverspeedWarning) Color(0xFFEF4444) else Color.White
                        )
                    }
                }
            }
        },
        containerColor = DeepNavy
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 1. REAL WORLD INTERACTIVE MAP (Google Satellite by default when MAPS_API_KEY is configured; OSM fallback otherwise)
            if (useGoogleMapEngine && isMapsKeyConfigured) {
                GoogleMapView(
                    modifier = Modifier.fillMaxSize().testTag("google_map_view"),
                    location = location,
                    hasLocationPermission = hasLocationPermission,
                    isJourneyActive = isJourneyActive,
                    originGeoPoint = originGeoPoint ?: location?.let { org.osmdroid.util.GeoPoint(it.latitude, it.longitude) },
                    destinationGeoPoint = destinationGeoPoint,
                    routePoints = routePoints,
                    destination = destinationName,
                    recenterTrigger = recenterTrigger,
                    zoomInTrigger = zoomInTrigger,
                    zoomOutTrigger = zoomOutTrigger,
                    resetBearingTrigger = resetBearingTrigger,
                    googleMapTypeMode = googleMapTypeMode,
                    safetyPois = safetyPois,
                    navigationBearingDegrees = navigationBearingDegrees,
                    isBearingAvailable = isBearingAvailable,
                    isFollowModeEnabled = isMapFollowModeEnabled,
                    onUserManualPan = { mainViewModel.onUserManualMapInteraction() },
                    onMapLoaded = {}
                )
            } else {
                OsmMapView(
                    modifier = Modifier.fillMaxSize().testTag("osm_map_view"),
                    location = location,
                    isJourneyActive = isJourneyActive,
                    originGeoPoint = originGeoPoint ?: location?.let { org.osmdroid.util.GeoPoint(it.latitude, it.longitude) },
                    destinationGeoPoint = destinationGeoPoint,
                    routePoints = routePoints,
                    destination = destinationName,
                    recenterTrigger = recenterTrigger,
                    zoomInTrigger = zoomInTrigger,
                    zoomOutTrigger = zoomOutTrigger,
                    resetBearingTrigger = resetBearingTrigger,
                    mapLayer = selectedMapLayer,
                    safetyPois = safetyPois,
                    navigationBearingDegrees = navigationBearingDegrees,
                    isBearingAvailable = isBearingAvailable,
                    isFollowModeEnabled = isMapFollowModeEnabled,
                    onUserManualPan = { mainViewModel.onUserManualMapInteraction() }
                )
            }

            // 2. FLOATING TOP NAVIGATION HEADER / ROUTE SELECTION FORM
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .zIndex(10f)
            ) {
                // Permission or Disabled Location Services Banner
                if (!hasLocationPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF7F1D1D), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Location permission required for live GPS & speed.",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier.testTag("grant_location_permission_button")
                        ) {
                            Text("GRANT", color = WarmAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                } else if (!isLocationServicesEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF7F1D1D), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Device GPS / Location services are turned off.",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        ) {
                            Text("ENABLE GPS", color = WarmAmber, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Overspeed Alert Banner
                if (isOverspeedWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFB91C1C), RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("overspeed_warning_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OVERSPEED WARNING: ${"%.1f".format(currentSpeed)} km/h exceeds limit (${overspeedThresholdKmh.toInt()} km/h)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Weak GPS Signal Warning Banner (Honest accuracy warning without pretending precise fix)
                if (isGpsSignalWeakWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF78350F).copy(alpha = 0.94f), RoundedCornerShape(12.dp))
                            .border(1.dp, WarmAmber, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("weak_gps_warning_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.GpsOff, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        val accWarn = locationAccuracy?.let { " (±${it.toInt()}m)" } ?: ""
                        Text(
                            text = "Weak GPS signal$accWarn — Retaining last reliable position until accurate fix arrives.",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // When journey is active and form is collapsed: show Turn-by-Turn Instruction Card & Navigation Header
                if (isJourneyActive && !isRouteFormExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(10.dp, RoundedCornerShape(16.dp))
                            .background(Color(0xFF064E3B).copy(alpha = 0.96f), RoundedCornerShape(16.dp))
                            .border(1.5.dp, SoftTeal, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("collapsed_navigation_header")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("turn_by_turn_instruction_card"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Default.TurnRight,
                                    contentDescription = "Upcoming Maneuver",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = routeStepText.ifEmpty { "Follow highlighted road route" },
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("turn_by_turn_primary_text")
                                    )
                                    val remDistLabel = remainingRoadDistanceKm?.let { "%.2f km remaining".format(it) }
                                        ?: routeDistance.ifEmpty { "Calculating distance" }
                                    val etaLabel = if (routeEta.isNotEmpty() && isRouteEtaValid) " • ETA $routeEta" else ""
                                    Text(
                                        text = "$remDistLabel$etaLabel • To: ${destinationName.ifEmpty { "Destination" }}",
                                        color = Color(0xFFD1FAE5),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = { isRouteFormExpanded = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("edit_route_button")
                            ) {
                                Icon(Icons.Default.EditLocationAlt, contentDescription = "Edit Route", tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit Route", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Expanded From & To Route Selection Form (Shown before journey starts, or when "Edit Route" is tapped)
                AnimatedVisibility(visible = !isJourneyActive || isRouteFormExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, RoundedCornerShape(18.dp))
                            .background(Color(0xFF0F172A).copy(alpha = 0.96f), RoundedCornerShape(18.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("route_selection_form_panel")
                    ) {
                        // FROM Starting Location Row (Always visible by default when form is expanded)
                        AnimatedVisibility(visible = showOriginField) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                ) {
                                    Text(
                                        text = "From",
                                        color = SoftTeal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(38.dp)
                                    )
                                    BasicTextField(
                                        value = searchOriginQuery,
                                        onValueChange = { searchOriginQuery = it },
                                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                        cursorBrush = SolidColor(Color(0xFF3B82F6)),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("origin_search_input"),
                                        decorationBox = { innerTextField ->
                                            if (searchOriginQuery.isEmpty()) {
                                                val gpsHint = location?.let {
                                                    "Current GPS (${"%.4f".format(it.latitude)}, ${"%.4f".format(it.longitude)})"
                                                } ?: "Current GPS Location (or search start place)"
                                                Text(gpsHint, color = TextMuted.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            innerTextField()
                                        }
                                    )
                                    if (isSearchingOrigin) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = SoftTeal
                                        )
                                    } else if (searchOriginQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                searchOriginQuery = ""
                                                focusManager.clearFocus()
                                            },
                                            modifier = Modifier.size(26.dp).testTag("clear_origin_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear Origin", tint = TextMuted, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    // "Use current location" action button
                                    TextButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            mainViewModel.useCurrentLocationAsOrigin()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("use_current_location_button")
                                    ) {
                                        Icon(Icons.Default.MyLocation, contentDescription = "Use Current GPS Location", tint = SoftTeal, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("My GPS", color = SoftTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                HorizontalDivider(color = Color(0xFF334155), modifier = Modifier.padding(bottom = 8.dp))
                            }
                        }

                        // TO Destination Search Bar Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "To",
                                color = Color(0xFF3B82F6),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(38.dp)
                            )
                            BasicTextField(
                                value = searchDestQuery,
                                onValueChange = { searchDestQuery = it },
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(Color(0xFF3B82F6)),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("destination_search_input"),
                                decorationBox = { innerTextField ->
                                    if (searchDestQuery.isEmpty()) {
                                        Text(
                                            "Search destination street, landmark, or city...",
                                            color = TextMuted.copy(alpha = 0.8f),
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (isRouteLoading || isSearchingDest) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF3B82F6)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else if (searchDestQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        searchDestQuery = ""
                                        mainViewModel.clearRoute()
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier.size(30.dp).testTag("clear_destination_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Destination", tint = TextMuted, modifier = Modifier.size(17.dp))
                                }
                            }

                            // Toggle Origin / Travel Mode button
                            IconButton(
                                onClick = { showOriginField = !showOriginField },
                                modifier = Modifier.size(30.dp).testTag("toggle_origin_field_button")
                            ) {
                                Icon(
                                    if (showOriginField) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle Start Point & Mode",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Travel Mode, Location-Only Option & Get Route / Recalculate Actions Row
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(
                                    selected = travelMode == "foot" && !isLocationOnlyMode,
                                    onClick = {
                                        mainViewModel.setLocationOnlyMode(false)
                                        mainViewModel.setTravelMode("foot")
                                    },
                                    label = { Text("Walk", fontSize = 11.sp) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    modifier = Modifier.testTag("travel_mode_walk_chip")
                                )
                                FilterChip(
                                    selected = travelMode == "driving" && !isLocationOnlyMode,
                                    onClick = {
                                        mainViewModel.setLocationOnlyMode(false)
                                        mainViewModel.setTravelMode("driving")
                                    },
                                    label = { Text("Drive", fontSize = 11.sp) },
                                    leadingIcon = {
                                        Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    modifier = Modifier.testTag("travel_mode_drive_chip")
                                )
                                FilterChip(
                                    selected = isLocationOnlyMode,
                                    onClick = { mainViewModel.setLocationOnlyMode(!isLocationOnlyMode) },
                                    label = { Text("GPS Only", fontSize = 11.sp) },
                                    modifier = Modifier.testTag("location_only_mode_chip")
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        showOriginResults = false
                                        showDestResults = false
                                        mainViewModel.requestRouteCalculation(
                                            originQuery = searchOriginQuery,
                                            destQuery = searchDestQuery
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("get_route_button")
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = "Get Route", tint = Color(0xFF3B82F6), modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (hasValidRoadRoute) "Recalculate" else "Get Route",
                                        color = Color(0xFF3B82F6),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (isJourneyActive) {
                                    TextButton(
                                        onClick = { isRouteFormExpanded = false },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("collapse_route_form_button")
                                    ) {
                                        Text("Done", color = SoftTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Explicit Opt-in Stationary Safety Check Setting (Disabled by default)
                        HorizontalDivider(color = Color(0xFF334155), modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { mainViewModel.setStationarySafetyCheckEnabled(!stationarySafetyCheckEnabled) }
                                .testTag("stationary_safety_check_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Stationary Safety Check (${if (stationarySafetyCheckEnabled) "Enabled" else "Off by default"})",
                                    color = if (stationarySafetyCheckEnabled) SoftTeal else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Prompts you if GPS + sensors detect no movement for ${stationaryThresholdSeconds}s during an active journey.",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = stationarySafetyCheckEnabled,
                                onCheckedChange = { mainViewModel.setStationarySafetyCheckEnabled(it) },
                                modifier = Modifier.testTag("stationary_safety_check_switch")
                            )
                        }
                    }
                }

                // Origin Autocomplete Dropdown
                if (showOriginResults && originSearchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .padding(top = 4.dp)
                            .background(Color(0xFF0F172A), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                            .testTag("origin_results_list")
                    ) {
                        items(originSearchResults) { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                        showOriginResults = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(res.displayName, color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(color = Color(0xFF1E293B))
                        }
                    }
                }

                // Destination Autocomplete Dropdown
                if (showDestResults && placesSearchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .padding(top = 4.dp)
                            .background(Color(0xFF1E293B), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                            .testTag("destination_results_list")
                    ) {
                        items(placesSearchResults) { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                        showDestResults = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF3B82F6), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(res.displayName, color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            HorizontalDivider(color = Color(0xFF334155))
                        }
                    }
                }

                // API / Routing Error Banner with Retry button
                apiErrorMessage?.let { errMsg ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E293B).copy(alpha = 0.95f), RoundedCornerShape(10.dp))
                            .border(1.dp, WarmAmber, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("routing_error_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = errMsg, color = Color.White, fontSize = 12.sp)
                        }
                        if (destinationGeoPoint != null) {
                            TextButton(
                                onClick = { mainViewModel.retryRouteCalculation() },
                                modifier = Modifier.testTag("recalculate_route_button")
                            ) {
                                Text("RETRY", color = WarmAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2B. COMPACT FLOATING SPEED INDICATOR ON MAP
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .background(Color(0xFF0F172A).copy(alpha = 0.92f), RoundedCornerShape(16.dp))
                    .border(
                        1.dp,
                        if (isOverspeedWarning) Color(0xFFEF4444) else Color(0xFF334155),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .zIndex(9f)
                    .testTag("compact_speed_indicator"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val compactSpeedVal = if (location != null && isSpeedReliable) {
                    "%.1f".format(currentSpeed)
                } else if (location != null) {
                    "0.0"
                } else {
                    "--"
                }
                Text(
                    text = compactSpeedVal,
                    color = if (isOverspeedWarning) Color(0xFFEF4444) else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "km/h",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                locationAccuracy?.let { acc ->
                    Text(
                        text = "±${acc.toInt()}m",
                        color = if (acc <= 40f) SoftTeal else WarmAmber,
                        fontSize = 9.sp
                    )
                }
            }

            // 3. FLOATING RIGHT-SIDE MAP CONTROLS (Map Layers, Zoom In/Out, Current Location)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .zIndex(9f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Map Layer Selector Button (Google Satellite, Hybrid, Standard & OpenStreetMap Layers)
                Box {
                    SmallFloatingActionButton(
                        onClick = { showLayerMenu = true },
                        containerColor = NavyPanel.copy(alpha = 0.95f),
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.size(46.dp).testTag("map_layer_button")
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = "Select Map Layer")
                    }
                    DropdownMenu(
                        expanded = showLayerMenu,
                        onDismissRequest = { showLayerMenu = false }
                    ) {
                        if (isMapsKeyConfigured) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Google Satellite (Default)",
                                        fontWeight = if (useGoogleMapEngine && googleMapTypeMode == "SATELLITE") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (useGoogleMapEngine && googleMapTypeMode == "SATELLITE") Icons.Default.Check else Icons.Default.SatelliteAlt,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    useGoogleMapEngine = true
                                    mainViewModel.setGoogleMapTypeMode("SATELLITE")
                                    showLayerMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Google Hybrid (Satellite + Streets)",
                                        fontWeight = if (useGoogleMapEngine && googleMapTypeMode == "HYBRID") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (useGoogleMapEngine && googleMapTypeMode == "HYBRID") Icons.Default.Check else Icons.Default.Public,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    useGoogleMapEngine = true
                                    mainViewModel.setGoogleMapTypeMode("HYBRID")
                                    showLayerMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Google Standard Map",
                                        fontWeight = if (useGoogleMapEngine && googleMapTypeMode == "NORMAL") FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (useGoogleMapEngine && googleMapTypeMode == "NORMAL") Icons.Default.Check else Icons.Default.Map,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    useGoogleMapEngine = true
                                    mainViewModel.setGoogleMapTypeMode("NORMAL")
                                    showLayerMenu = false
                                }
                            )
                            HorizontalDivider()
                        }
                        OsmMapLayer.entries.forEach { layer ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = layer.label,
                                        fontWeight = if (!useGoogleMapEngine && selectedMapLayer == layer) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (!useGoogleMapEngine && selectedMapLayer == layer) Icons.Default.Check else Icons.Default.Map,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    useGoogleMapEngine = false
                                    selectedMapLayer = layer
                                    showLayerMenu = false
                                }
                            )
                        }
                    }
                }

                // Compass / Reset Map Rotation Button (North-Up)
                SmallFloatingActionButton(
                    onClick = { resetBearingTrigger++ },
                    containerColor = NavyPanel.copy(alpha = 0.95f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp).testTag("compass_reset_bearing_button")
                ) {
                    Icon(Icons.Default.Explore, contentDescription = "Reset Map Rotation to North")
                }

                // Zoom In Button
                SmallFloatingActionButton(
                    onClick = { zoomInTrigger++ },
                    containerColor = NavyPanel.copy(alpha = 0.95f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp).testTag("zoom_in_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In")
                }

                // Zoom Out Button
                SmallFloatingActionButton(
                    onClick = { zoomOutTrigger++ },
                    containerColor = NavyPanel.copy(alpha = 0.95f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp).testTag("zoom_out_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
                }

                // Recenter on Current GPS Location Button
                FloatingActionButton(
                    onClick = {
                        mainViewModel.recenterCameraOnCurrentLocation()
                        recenterTrigger++
                        if (location == null) {
                            mainViewModel.retryGpsConnection()
                        }
                    },
                    containerColor = if (isMapFollowModeEnabled) Color(0xFF3B82F6) else NavyPanel.copy(alpha = 0.95f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(50.dp).testTag("recenter_map_button")
                ) {
                    Icon(
                        if (isBearingAvailable) Icons.Default.Navigation else Icons.Default.MyLocation,
                        contentDescription = "Center on my GPS location"
                    )
                }
            }

            // 4. EXPANDABLE / COLLAPSIBLE BOTTOM SAFETY & NAVIGATION PANEL
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .shadow(16.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xFF0F172A).copy(alpha = 0.97f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .zIndex(11f)
                    .testTag("journey_bottom_sheet")
            ) {
                // Sheet Collapse / Expand Handle Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isBottomSheetExpanded = !isBottomSheetExpanded }
                        .padding(vertical = 4.dp)
                        .testTag("toggle_bottom_sheet_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (location != null) SoftTeal else WarmAmber, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val coordText = location?.let {
                            "GPS: ${"%.5f".format(it.latitude)}, ${"%.5f".format(it.longitude)}"
                        } ?: "Waiting for live GPS signal..."
                        Text(coordText, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isBottomSheetExpanded) "Collapse" else "Journey Stats",
                            color = Color(0xFF3B82F6),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            if (isBottomSheetExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                            contentDescription = "Toggle Bottom Panel",
                            tint = Color(0xFF3B82F6),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Compact 1-line summary when bottom sheet is collapsed so map occupies ~80% of screen
                if (!isBottomSheetExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("collapsed_bottom_summary"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val remDistText = remainingRoadDistanceKm?.let { "${"%.2f".format(it)} km left" }
                            ?: routeDistance.ifEmpty { "GPS Active" }
                        Text(
                            text = "${routeEta.ifEmpty { "-- min" }} • $remDistText",
                            color = if (isRouteEtaValid || routeEta.isEmpty()) Color.White else WarmAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Moved: ${"%.2f".format(distanceTravelled)} km",
                            color = SoftTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Expandable Journey Statistics, Speedometer, Route Diagnostics & Step Instructions
                AnimatedVisibility(visible = isBottomSheetExpanded) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))

                        // Speedometer & Telemetry Row
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E293B), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("speedometer_panel")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("LIVE GPS SPEED", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    val speedDisplay = if (location != null && isSpeedReliable) {
                                        "%.1f km/h".format(currentSpeed)
                                    } else if (location != null) {
                                        "0.0 km/h (Low Acc)"
                                    } else {
                                        "-- km/h"
                                    }
                                    Text(
                                        text = speedDisplay,
                                        color = if (isOverspeedWarning) Color(0xFFEF4444) else Color.White,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.testTag("current_speed_text")
                                    )
                                    val accDisplay = locationAccuracy?.let { "GPS Acc: ±${it.toInt()}m" } ?: "GPS Acc: --"
                                    Text(accDisplay, color = TextMuted, fontSize = 11.sp)
                                }

                                // Avg & Max Journey Speed + Journey Progress + Threshold
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Avg: ${"%.1f".format(averageSpeed)} km/h | Max: ${"%.1f".format(maxSpeed)} km/h",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isJourneyActive) {
                                        val mins = journeyTimeSeconds / 60L
                                        val secs = journeyTimeSeconds % 60L
                                        Text(
                                            text = "Moved: ${"%.2f".format(distanceTravelled)} km • Time: ${mins}m ${secs}s",
                                            color = SoftTeal,
                                            fontSize = 11.sp
                                        )
                                    } else {
                                        Text(
                                            text = "Speed Limit Alert: ${overspeedThresholdKmh.toInt()} km/h",
                                            color = SoftTeal,
                                            fontSize = 11.sp,
                                            modifier = Modifier.clickable { showThresholdDialog = true }
                                        )
                                    }
                                    Text(
                                        text = "Brake SOS (≥60 km/h): ${if (emergencyBrakingEnabled) "ON" else "OFF"}",
                                        color = if (emergencyBrakingEnabled) SoftTeal else TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "GPS speed may be inaccurate indoors, in tunnels, or under poor satellite reception.",
                                color = TextMuted.copy(alpha = 0.85f),
                                fontSize = 10.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // ETA, Road Distance, Straight-line Distance & Status Chip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = routeEta.ifEmpty { "-- min" },
                                        color = if (isRouteEtaValid || routeEta.isEmpty()) Color(0xFF3B82F6) else WarmAmber,
                                        fontSize = if (isRouteEtaValid || routeEta.isEmpty()) 22.sp else 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false).testTag("route_eta_text")
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val roadDistDisplay = when {
                                        routeDistance == "Route unavailable" -> "(Route unavailable)"
                                        routeDistance.isEmpty() -> "(No road route)"
                                        else -> "($routeDistance road)"
                                    }
                                    Text(
                                        text = roadDistDisplay,
                                        color = if (routeDistance == "Route unavailable") WarmAmber else Color.White,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(bottom = 2.dp).testTag("route_distance_text")
                                    )
                                }
                                val providerInfo = if (straightLineDistText != null) {
                                    "$straightLineDistText • $routingProviderStatus"
                                } else {
                                    "Route Provider: $routingProviderStatus"
                                }
                                Text(
                                    text = providerInfo,
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("direct_distance_and_provider_text")
                                )
                            }

                            // Safety Status Chip
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (isJourneyActive) Color(0xFF064E3B) else Color(0xFF1E293B),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = if (isJourneyActive) SoftTeal else TextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = safetyLevel,
                                        color = if (isJourneyActive) SoftTeal else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Transparent Route Diagnostics Panel (Provider, Profile, Direct vs Road Distance, Validation Status)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E293B).copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("route_diagnostics_panel")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Provider: $routingProviderName",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("diagnostic_provider_text")
                                )
                                Text(
                                    text = "Profile: $routingProfileUsed",
                                    color = SoftTeal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("diagnostic_profile_text")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Direct: ${straightLineDistText ?: "--"}",
                                    color = TextMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.testTag("diagnostic_direct_distance_text")
                                )
                                Text(
                                    text = "Road: ${routeDistance.ifEmpty { "--" }}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    modifier = Modifier.testTag("diagnostic_road_distance_text")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Status: $routeCalculationStatus",
                                    color = if (isRouteEtaValid || routePoints.isEmpty()) TextMuted else WarmAmber,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).testTag("diagnostic_calc_status_text")
                                )
                                if ((!isRouteEtaValid || routeDistance == "Route unavailable") && destinationGeoPoint != null) {
                                    TextButton(
                                        onClick = { mainViewModel.retryRouteCalculation() },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(24.dp).testTag("diagnostic_retry_route_button")
                                    ) {
                                        Text("Retry", color = WarmAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Navigation Step & Live Route Progress Panel
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E293B), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                                .testTag("route_progress_panel")
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (isJourneyActive) Icons.Default.SubdirectoryArrowRight else Icons.Default.Navigation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = routeStepText.ifEmpty {
                                                if (isJourneyActive) "Following planned road route" else "No journey in progress"
                                            },
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val subText = routeStepSubtext.ifEmpty {
                                            if (isJourneyActive) "Live GPS & route deviation monitoring active" else "Select From & To above, or enable 'GPS Only' mode to start"
                                        }
                                        Text(subText, color = TextMuted, fontSize = 12.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = Color(0xFF334155))
                                Spacer(modifier = Modifier.height(6.dp))

                                val remainingText = remainingRoadDistanceKm?.let {
                                    "Remaining Road: ${"%.2f".format(it)} km"
                                } ?: if (hasValidRoadRoute) {
                                    "Remaining Road: $routeDistance"
                                } else {
                                    "Remaining Road: --"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = remainingText,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("remaining_road_distance_text")
                                    )
                                    Text(
                                        text = "Travelled: ${"%.2f".format(distanceTravelled)} km",
                                        color = SoftTeal,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("distance_travelled_text")
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Route Status: $routeDeviationStatusText",
                                        color = if (showDeviationWarning) Color(0xFFEF4444) else TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("route_deviation_status_text")
                                    )
                                    Text(
                                        text = bearingStatusText,
                                        color = if (isBearingAvailable) SoftTeal else TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("bearing_status_text")
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Voice: $voiceGuidanceStatusText",
                                    color = if (isVoiceGuidanceEnabled && !isVoiceMuted) SoftTeal else TextMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("voice_guidance_status_text")
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tracking: $navigationTrackingStatusText • Stationary Check: ${stationarySafetyState.name}",
                                    color = TextMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.testTag("navigation_tracking_status_text")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Action Buttons Row (SOS + Start/End Journey)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEF4444))
                            .clickable { showSosConfirmDialog = true }
                            .testTag("safe_walk_sos_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Warning, contentDescription = "Trigger SOS", tint = Color.White, modifier = Modifier.size(20.dp))
                            Text("SOS", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = {
                            if (isJourneyActive) {
                                mainViewModel.endJourneyManual()
                            } else if (canStartJourneyNow) {
                                val label = if (isLocationOnlyMode && destinationName.isEmpty()) {
                                    "Location-Only Tracking"
                                } else {
                                    destinationName.ifEmpty { searchDestQuery.ifEmpty { "Selected Route" } }
                                }
                                mainViewModel.startJourney(label)
                            }
                        },
                        enabled = canStartJourneyNow,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("journey_toggle_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isJourneyActive) Color(0xFF1E293B) else Color(0xFF3B82F6),
                            contentColor = if (isJourneyActive) Color(0xFFEF4444) else Color.White,
                            disabledContainerColor = Color(0xFF1E293B).copy(alpha = 0.5f),
                            disabledContentColor = TextMuted
                        )
                    ) {
                        Icon(
                            if (isJourneyActive) Icons.Default.StopCircle else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val btnLabel = when {
                            isJourneyActive -> "End Journey"
                            isLocationOnlyMode && !hasValidRoadRoute -> "Start Location-Only"
                            else -> "Start Journey"
                        }
                        Text(
                            btnLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Flashing Emergency Braking / Sudden Deceleration Modal
    activeBrakingIncident?.let { incident ->
        EmergencyBrakingAlertDialog(
            incident = incident,
            remainingSeconds = brakingAlertRemainingSeconds,
            lastSosDispatchStatus = lastSosDispatchStatus,
            onImSafe = { mainViewModel.acknowledgeEmergencyBrakingSafe() },
            onSendSosNow = { mainViewModel.triggerEmergencyBrakingSosNow() },
            onCancelAccidental = { mainViewModel.cancelAccidentalEmergencyBraking() },
            onRetrySos = { mainViewModel.retryEmergencyBrakingSos(incident.incidentId) },
            onDismissResolved = { mainViewModel.dismissResolvedBrakingIncident() }
        )
    }

    // SOS Emergency Confirmation Dialog
    if (showSosConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSosConfirmDialog = false },
            title = { Text("Activate Emergency SOS?", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold) },
            text = {
                Text("This will start the emergency SOS countdown, sound the alarm siren, and dispatch your live GPS location to your saved emergency contacts.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSosConfirmDialog = false
                        mainViewModel.triggerManualSOS()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("ACTIVATE SOS NOW", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSosConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Configurable Overspeed Warning Threshold Dialog
    if (showThresholdDialog) {
        var sliderVal by remember(overspeedThresholdKmh) { mutableFloatStateOf(overspeedThresholdKmh) }
        AlertDialog(
            onDismissRequest = { showThresholdDialog = false },
            title = { Text("Overspeed Warning Threshold", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Receive a visual and voice warning when reliable GPS speed exceeds this threshold:",
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${sliderVal.toInt()} km/h",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF3B82F6)
                    )
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = 20f..160f,
                        steps = 27
                    )
                    Text(
                        "Note: GPS ground speed depends on satellite reception and does not replace a vehicle's calibrated speedometer.",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    mainViewModel.setOverspeedThreshold(sliderVal)
                    showThresholdDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showThresholdDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Off-Route Deviation Safety Prompt Dialog
    if (showDeviationWarning) {
        AlertDialog(
            onDismissRequest = { mainViewModel.respondToDeviationPrompt(isSafe = true) },
            modifier = Modifier.testTag("deviation_warning_dialog"),
            title = { Text("Off-Route Deviation Detected", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "You have moved more than ${deviationThresholdMeters.toInt()} meters away from the active route across multiple GPS updates. Are you safe?"
                )
            },
            confirmButton = {
                Button(
                    onClick = { mainViewModel.respondToDeviationPrompt(isSafe = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTeal),
                    modifier = Modifier.testTag("deviation_safe_button")
                ) {
                    Text("I Am Safe")
                }
            },
            dismissButton = {
                Button(
                    onClick = { mainViewModel.respondToDeviationPrompt(isSafe = false) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier.testTag("deviation_sos_button")
                ) {
                    Text("Trigger SOS")
                }
            }
        )
    }

    // Opt-In Stationary Safety Check Dialog (Strictly disabled unless user explicitly enabled Stationary Safety Check)
    if (showMovementPrompt && stationarySafetyCheckEnabled) {
        AlertDialog(
            onDismissRequest = { mainViewModel.acknowledgeStationarySafe() },
            modifier = Modifier.testTag("stationary_alert_dialog"),
            title = { Text("No Movement Detected", color = WarmAmber, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Stationary Safety Check noticed no movement for over $stationaryThresholdSeconds seconds during your active Safe Walk. Are you safe?"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "$stationaryAlertRemainingSeconds seconds until automatic SOS",
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        modifier = Modifier.testTag("stationary_countdown_text")
                    )
                    stationaryIncidentId?.let { incId ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Incident: $incId",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { mainViewModel.acknowledgeStationarySafe() },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTeal),
                    modifier = Modifier.testTag("stationary_im_safe_button")
                ) {
                    Text("I'M SAFE")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { mainViewModel.cancelStationaryAlert() },
                        modifier = Modifier.testTag("stationary_cancel_alert_button")
                    ) {
                        Text("Cancel Alert")
                    }
                    Button(
                        onClick = { mainViewModel.triggerStationarySos() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.testTag("stationary_trigger_sos_button")
                    ) {
                        Text("Trigger SOS")
                    }
                }
            }
        )
    }
}

@Composable
fun EmergencyBrakingAlertDialog(
    incident: com.example.data.model.EmergencyBrakingIncident,
    remainingSeconds: Int,
    lastSosDispatchStatus: String?,
    onImSafe: () -> Unit,
    onSendSosNow: () -> Unit,
    onCancelAccidental: () -> Unit,
    onRetrySos: () -> Unit,
    onDismissResolved: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "braking_flash")
    val flashColor by infiniteTransition.animateColor(
        initialValue = Color(0xFF991B1B),
        targetValue = Color(0xFFDC2626),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flash_bg"
    )

    Dialog(
        onDismissRequest = { /* Require explicit user action */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .padding(20.dp)
                .testTag("emergency_braking_alert_dialog"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(flashColor)
                    .border(2.dp, Color.White, RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Emergency Braking Warning",
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Possible emergency braking detected.",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Are you safe?",
                    color = Color(0xFFFEF08A),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Speed dropped from ${"%.1f".format(incident.preBrakingSpeedKmh)} km/h to ${"%.1f".format(incident.postBrakingSpeedKmh)} km/h (${"%.1f".format(incident.decelerationMps2)} m/s²)",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (incident.status == "ALERT_ACTIVE") {
                    Text(
                        text = "$remainingSeconds",
                        color = Color.White,
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("braking_countdown_text")
                    )
                    Text(
                        text = "seconds until automatic SOS to saved emergency contacts",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = onImSafe,
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTeal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("braking_im_safe_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "I'M SAFE",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onSendSosNow,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .border(1.dp, Color.White, RoundedCornerShape(14.dp))
                            .testTag("braking_send_sos_now_button")
                    ) {
                        Icon(Icons.Default.Sos, contentDescription = null, tint = Color(0xFFFEF08A))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SEND SOS NOW",
                            color = Color(0xFFFEF08A),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = onCancelAccidental,
                        modifier = Modifier.testTag("braking_cancel_accidental_button")
                    ) {
                        Text(
                            text = "Cancel Accidental Alert",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    // SOS workflow has been initiated — display honest status and retry/dismiss options
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A).copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = lastSosDispatchStatus ?: incident.status,
                                color = Color(0xFFFEF08A),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("braking_sos_status_text")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = incident.dispatchSummary,
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRetrySos,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("braking_retry_sos_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry SOS", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onDismissResolved,
                            colors = ButtonDefaults.buttonColors(containerColor = SoftTeal),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("braking_dismiss_resolved_button")
                        ) {
                            Text("I'M SAFE / CLOSE", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
