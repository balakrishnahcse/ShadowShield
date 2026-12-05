with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'a') as f:
    f.write("""
@Composable
fun OsmMapView(
    modifier: Modifier = Modifier,
    location: android.location.Location?,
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

    androidx.compose.runtime.LaunchedEffect(location, routePoints, destinationLatLng) {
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
        }
        
        // Add Destination Marker
        if (destinationLatLng != null) {
            val destMarker = Marker(mapView).apply {
                position = GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Destination"
            }
            mapView.overlays.add(destMarker)
        }
        
        // Add Current Location Marker
        if (location != null) {
            val geoPoint = GeoPoint(location.latitude, location.longitude)
            val locMarker = Marker(mapView).apply {
                position = geoPoint
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = androidx.core.content.ContextCompat.getDrawable(context, android.R.drawable.presence_online)
                title = "You are here"
            }
            mapView.overlays.add(locMarker)
            
            // Recenter if not journey active or first time
            mapView.controller.animateTo(geoPoint)
        }
        
        mapView.invalidate()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}
""")
