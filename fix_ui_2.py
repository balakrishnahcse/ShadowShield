import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# 1. Update OsmMapView declaration to remove location
osm_map_old = r'fun OsmMapView\([\s\S]*?modifier = modifier\s*\)\s*\}'
osm_map_new = """fun OsmMapView(
    modifier: Modifier = Modifier,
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
        
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}"""
content = re.sub(osm_map_old, osm_map_new, content)

# 2. Update OsmMapView call
map_call_old = r'OsmMapView\(\s*modifier = Modifier\.fillMaxSize\(\),\s*location = location,\s*originLatLng = originLatLng,\s*isJourneyActive = isJourneyActive,\s*destinationLatLng = destinationLatLng,\s*routePoints = routePoints\s*\)'
map_call_new = """OsmMapView(
                modifier = Modifier.fillMaxSize(),
                originLatLng = originLatLng,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )"""
content = re.sub(map_call_old, map_call_new, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
