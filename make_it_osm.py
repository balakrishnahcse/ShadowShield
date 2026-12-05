import re

with open('fix_my_safe_route.py', 'r') as f:
    content = f.read()

# Replace Google Maps imports with OSM imports
google_imports = """import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*"""
osm_imports = """import com.google.android.gms.maps.model.LatLng
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Marker
import androidx.compose.ui.viewinterop.AndroidView"""
content = content.replace(google_imports, osm_imports)

# Remove CameraPositionState
camera_pattern = r'val cameraPositionState = rememberCameraPositionState[\s\S]*?\}\n\n'
content = re.sub(camera_pattern, '', content)

# Replace GoogleMap with OsmMapView
google_map = r'// Google Map Background[\s\S]*?if \(destinationLatLng != null\) \{[\s\S]*?\}\s*\}\s*\}'
osm_map_call = """// OpenStreetMap Background
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                originLatLng = originLatLng,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )"""
content = re.sub(google_map, osm_map_call, content)

# Add OsmMapView composable at the bottom
osm_map_composable = """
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
content = content.replace('"}', osm_map_composable + '"}')

# Update references
content = content.replace('triggerSos("Emergency Button Pressed")', 'triggerManualSOS()')
content = content.replace('startJourney()', 'startJourney(destinationName)')

# Handle imports correctly (Fix colors missing)
colors_dec = """
val DarkBackground = Color(0xFF131313)
val DarkSurface = Color(0xFF1c1b1b)
val GreenAccent = Color(0xFF44dfab)
val LightBlue = Color(0xFFadc7ff)
val SosRed = Color(0xFFffb4ab)
"""
content = content.replace('@OptIn(ExperimentalMaterial3Api::class)', colors_dec + '\n@OptIn(ExperimentalMaterial3Api::class)')
content = content.replace('import com.example.ui.theme.DarkBackground\n', '')
content = content.replace('import com.example.ui.theme.DarkSurface\n', '')
content = content.replace('import com.example.ui.theme.GreenAccent\n', '')
content = content.replace('import com.example.ui.theme.LightBlue\n', '')
content = content.replace('import com.example.ui.theme.SosRed\n', '')
content = content.replace('Icons.AutoMirrored.Filled.TurnRight', 'Icons.AutoMirrored.Filled.ArrowForward')

with open('fix_my_safe_route.py', 'w') as f:
    f.write(content)

