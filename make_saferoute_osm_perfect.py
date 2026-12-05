import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# 1. Add OSM imports
osm_imports = """
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Marker
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.maps.model.LatLng
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
"""
content = content.replace("import java.util.*\n", "import java.util.*\n" + osm_imports)

# 2. Add extra ViewModel states
states_to_add = """
    val originName by mainViewModel.origin.collectAsState()
    val originLatLng by mainViewModel.originLatLng.collectAsState()
    val routeStepText by mainViewModel.routeStepText.collectAsState()
    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsState()
    val isFallDetected by mainViewModel.isFallDetectedDuringJourney.collectAsState()
    
    val focusManager = LocalFocusManager.current
    var activeSearchField by remember { mutableStateOf("none") }
    var originInput by remember { mutableStateOf("") }
    val searchResults by mainViewModel.placesSearchResults.collectAsState()
    val originSearchResults by mainViewModel.originSearchResults.collectAsState()
    
    var hasLocationPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasLocationPermission) mainViewModel.startLocationUpdates()
    }
    LaunchedEffect(Unit) {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(originName) { originInput = originName }
    LaunchedEffect(destination) { destinationInput = destination }
"""
content = content.replace("val routePoints by mainViewModel.routePoints.collectAsState()", "val routePoints by mainViewModel.routePoints.collectAsState()" + states_to_add)

# 3. Replace Gray Box with OsmMapView
map_placeholder = r'Box\(modifier = Modifier\.fillMaxSize\(\)\.background\(Color\.DarkGray\), contentAlignment = Alignment\.Center\) \{[\s\S]*?Text\("Map Placeholder"[\s\S]*?\}\s*\}'
map_replacement = """
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                originLatLng = originLatLng,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )
"""
content = re.sub(map_placeholder, map_replacement, content)

# 4. Add the OsmMapView composable at the bottom
osm_composable = """
@Composable
fun OsmMapView(
    modifier: Modifier = Modifier,
    originLatLng: LatLng?,
    isJourneyActive: Boolean,
    destinationLatLng: LatLng?,
    routePoints: List<LatLng>
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val mapView = androidx.compose.runtime.remember {
        Configuration.getInstance().load(context, android.preference.PreferenceManager.getDefaultSharedPreferences(context))
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(40.7128, -74.0060))
        }
    }

    androidx.compose.runtime.LaunchedEffect(routePoints, destinationLatLng, originLatLng) {
        mapView.overlays.clear()
        
        if (routePoints.isNotEmpty()) {
            val polyline = Polyline().apply {
                color = android.graphics.Color.BLUE
                width = 12f
            }
            val geoPoints = routePoints.map { GeoPoint(it.latitude, it.longitude) }
            polyline.setPoints(geoPoints)
            mapView.overlays.add(polyline)
            
            if (geoPoints.isNotEmpty()) {
                val boundingBox = org.osmdroid.util.BoundingBox.fromGeoPoints(geoPoints)
                mapView.postDelayed({ mapView.zoomToBoundingBox(boundingBox, true) }, 500)
            }
        }
        
        if (destinationLatLng != null) {
            val destMarker = Marker(mapView).apply {
                position = GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Destination"
            }
            mapView.overlays.add(destMarker)
            if (routePoints.isEmpty()) { mapView.controller.animateTo(destMarker.position) }
        }
        
        if (originLatLng != null) {
            val originMarker = Marker(mapView).apply {
                position = GeoPoint(originLatLng.latitude, originLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Origin"
            }
            mapView.overlays.add(originMarker)
            if (routePoints.isEmpty() && destinationLatLng == null) { mapView.controller.animateTo(originMarker.position) }
        }
        
        mapView.invalidate()
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
"""
content += osm_composable

# 5. Fix TextFields for Search (Origin & Destination)
origin_field_regex = r'OutlinedTextField\(\s*value = destinationInput,.*?label = \{ Text\("Search destination.*?\)'
origin_replacement = """
                        // Origin Field
                        OutlinedTextField(
                            value = originInput,
                            onValueChange = { originInput = it; activeSearchField = "origin"; mainViewModel.searchOriginPlaces(it) },
                            placeholder = { Text("From", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.GpsFixed, contentDescription = null, tint = GreenAccent) },
                            trailingIcon = {
                                if (originInput.isNotEmpty()) {
                                    IconButton(onClick = { originInput = ""; mainViewModel.searchOriginPlaces("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                activeSearchField = "origin"; mainViewModel.searchOriginPlaces(originInput)
                            }),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = Color.DarkGray,
                                focusedBorderColor = LightBlue,
                                unfocusedTextColor = Color.White,
                                focusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (activeSearchField == "origin" && originSearchResults.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).background(DarkBackground)) {
                                items(originSearchResults) { res ->
                                    Text(
                                        text = res.displayName,
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            focusManager.clearFocus()
                                            mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                        }.padding(12.dp)
                                    )
                                }
                            }
                        }

                        // Destination Field
                        OutlinedTextField(
                            value = destinationInput,
                            onValueChange = { destinationInput = it; activeSearchField = "destination"; mainViewModel.searchPlaces(it) },
                            placeholder = { Text("Where do you want to go?", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = SosRed) },
                            trailingIcon = {
                                if (destinationInput.isNotEmpty()) {
                                    IconButton(onClick = { destinationInput = ""; mainViewModel.searchPlaces("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                activeSearchField = "destination"; mainViewModel.searchPlaces(destinationInput)
                            }),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = Color.DarkGray,
                                focusedBorderColor = LightBlue,
                                unfocusedTextColor = Color.White,
                                focusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (activeSearchField == "destination" && searchResults.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).background(DarkBackground)) {
                                items(searchResults) { res ->
                                    Text(
                                        text = res.displayName,
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            focusManager.clearFocus()
                                            mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                        }.padding(12.dp)
                                    )
                                }
                            }
                        }
"""
content = re.sub(origin_field_regex, origin_replacement, content, flags=re.DOTALL)

# 6. Fix Start Journey / End Journey logic (Icons.AutoMirrored.Filled.TurnRight -> ArrowForward)
content = content.replace("Icons.AutoMirrored.Filled.TurnRight", "Icons.AutoMirrored.Filled.ArrowForward")
content = content.replace("startJourney()", "startJourney(destinationInput)")
content = content.replace('triggerSos("Emergency Button Pressed")', "triggerManualSOS()")
content = content.replace("routeStepText", "routeStepText") # Just making sure it exists

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

