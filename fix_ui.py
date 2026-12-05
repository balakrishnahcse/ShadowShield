import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# 1. Update variables inside SafeRouteScreen
var_updates = """    val searchResults by mainViewModel.placesSearchResults.collectAsState()
    val originSearchResults by mainViewModel.originSearchResults.collectAsState()
    val origin by mainViewModel.origin.collectAsState()
    var activeSearchField by remember { mutableStateOf("none") }
    
    var recenterTrigger by remember { mutableIntStateOf(0) }
    var destinationInput by remember { mutableStateOf("") }
    var originInput by remember { mutableStateOf("") }
    
    LaunchedEffect(destination) {
        if (destination.isNotEmpty()) destinationInput = destination
    }
    LaunchedEffect(origin) {
        if (origin.isNotEmpty()) originInput = origin
    }"""
content = re.sub(r'val searchResults by mainViewModel.*?LaunchedEffect\(destination\) \{.*?\n\s*\}', var_updates, content, flags=re.DOTALL)

# 2. Fix the Origin text field (Screen 1)
origin_field_old = r'// Current Location\s*OutlinedTextField\([\s\S]*?shape = RoundedCornerShape\(12\.dp\)\s*\)'
origin_field_new = """// Origin
                            OutlinedTextField(
                                value = originInput,
                                onValueChange = { 
                                    originInput = it
                                    activeSearchField = "origin"
                                    mainViewModel.searchOriginPlaces(it)
                                },
                                placeholder = { Text("Where from?", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.GpsFixed, contentDescription = null, tint = GreenAccent) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedBorderColor = LightBlue,
                                    unfocusedTextColor = Color.White,
                                    focusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                            
                            if (activeSearchField == "origin" && originSearchResults.isNotEmpty()) {
                                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                                    items(originSearchResults) { result ->
                                        val mainText = result.displayName.split(",").firstOrNull() ?: ""
                                        Column(modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            mainViewModel.selectOriginPlace(mainText, result.lat, result.lon)
                                        }.padding(12.dp)) {
                                            Text(mainText, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text(result.displayName, color = Color.Gray, fontSize = 12.sp)
                                        }
                                        HorizontalDivider(color = Color.DarkGray)
                                    }
                                }
                            }"""
content = re.sub(origin_field_old, origin_field_new, content)

# 3. Add originLatLng to OsmMapView call
map_call_old = r'OsmMapView\(\s*modifier = Modifier\.fillMaxSize\(\),\s*location = location,\s*isJourneyActive = isJourneyActive,\s*destinationLatLng = destinationLatLng,\s*routePoints = routePoints\s*\)'
map_call_new = """val originLatLng by mainViewModel.originLatLng.collectAsState()
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                originLatLng = originLatLng,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )"""
content = re.sub(map_call_old, map_call_new, content)

# 4. Modify OsmMapView implementation
osm_map_old = r'fun OsmMapView\([\s\S]*?modifier = modifier\s*\)\s*\}'
osm_map_new = """fun OsmMapView(
    modifier: Modifier = Modifier,
    location: android.location.Location?,
    originLatLng: com.google.android.gms.maps.model.LatLng?,
    isJourneyActive: Boolean,
    destinationLatLng: com.google.android.gms.maps.model.LatLng?,
    routePoints: List<com.google.android.gms.maps.model.LatLng>
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val mapView = androidx.compose.runtime.remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.0)
        }
    }

    androidx.compose.runtime.LaunchedEffect(location, routePoints, destinationLatLng, originLatLng) {
        mapView.overlays.clear()
        
        // Add Route
        if (routePoints.isNotEmpty()) {
            val polyline = Polyline().apply {
                color = android.graphics.Color.BLUE
                width = 12f
            }
            val geoPoints = routePoints.map { GeoPoint(it.latitude, it.longitude) }
            polyline.setPoints(geoPoints)
            mapView.overlays.add(polyline)
            
            // Zoom to route
            if (geoPoints.isNotEmpty()) {
                val boundingBox = org.osmdroid.util.BoundingBox.fromGeoPoints(geoPoints)
                mapView.post {
                    mapView.zoomToBoundingBox(boundingBox, true)
                }
            }
        }
        
        // Add Destination Marker
        if (destinationLatLng != null) {
            val destMarker = Marker(mapView).apply {
                position = GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Destination"
            }
            mapView.overlays.add(destMarker)
            if (routePoints.isEmpty()) {
                mapView.controller.animateTo(destMarker.position)
            }
        }
        
        // Add Origin Marker
        if (originLatLng != null) {
            val originMarker = Marker(mapView).apply {
                position = GeoPoint(originLatLng.latitude, originLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Origin"
            }
            mapView.overlays.add(originMarker)
            if (routePoints.isEmpty() && destinationLatLng == null) {
                mapView.controller.animateTo(originMarker.position)
            }
        }
        
        // Add Current Location Marker only if Journey is Active
        if (isJourneyActive && location != null) {
            val geoPoint = GeoPoint(location.latitude, location.longitude)
            val locMarker = Marker(mapView).apply {
                position = geoPoint
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = androidx.core.content.ContextCompat.getDrawable(context, android.R.drawable.presence_online)
                title = "You are here"
            }
            mapView.overlays.add(locMarker)
            mapView.controller.animateTo(geoPoint)
        }
        
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}"""
content = re.sub(osm_map_old, osm_map_new, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
