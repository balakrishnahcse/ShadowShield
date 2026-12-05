import re

# 1. Fix SafeRouteScreen
with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Replace GoogleMap with OsmMapView
google_map_pattern = r'// Google Map Background.*?GoogleMap\([\s\S]*?\}\s*\}'
osm_map_call = """// OpenStreetMap Background
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                originLatLng = originLatLng,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )"""
content = re.sub(google_map_pattern, osm_map_call, content, flags=re.DOTALL)

# Remove CameraPositionState and bounds logic
camera_logic_pattern = r'val cameraPositionState = rememberCameraPositionState[\s\S]*?LaunchedEffect\(routePoints, originLatLng, destinationLatLng, location\) \{[\s\S]*?\}'
content = re.sub(camera_logic_pattern, '', content)

# Remove Google Maps imports
content = re.sub(r'import com\.google\.maps\.android\.compose\..*\n', '', content)

# Add Osm imports if missing
if 'import org.osmdroid' not in content:
    osm_imports = """
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Marker
import androidx.compose.ui.viewinterop.AndroidView
"""
    content = content.replace('import androidx.compose.ui.unit.sp\n', 'import androidx.compose.ui.unit.sp\n' + osm_imports)

# Add OsmMapView composable at the end
osm_map_view_code = """
@Composable
fun OsmMapView(
    modifier: Modifier = Modifier,
    originLatLng: com.google.android.gms.maps.model.LatLng?,
    isJourneyActive: Boolean,
    destinationLatLng: com.google.android.gms.maps.model.LatLng?,
    routePoints: List<com.google.android.gms.maps.model.LatLng>
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val mapView = androidx.compose.runtime.remember {
        Configuration.getInstance().load(context, android.preference.PreferenceManager.getDefaultSharedPreferences(context))
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.0)
            // Default center if nothing is set
            controller.setCenter(GeoPoint(40.7128, -74.0060)) // NYC default
        }
    }

    androidx.compose.runtime.LaunchedEffect(routePoints, destinationLatLng, originLatLng) {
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
                mapView.postDelayed({
                    mapView.zoomToBoundingBox(boundingBox, true)
                }, 500)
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
        
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}
"""
if 'fun OsmMapView(' not in content:
    content += osm_map_view_code

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

