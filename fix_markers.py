import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

target_loc = """                val locationMarker = Marker(mapView)
                locationMarker.position = geoPoint
                locationMarker.title = "Current Location"
                locationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)"""
replacement_loc = """                val locationMarker = Marker(mapView)
                locationMarker.position = geoPoint
                locationMarker.title = "Current Location"
                locationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                val locIcon = androidx.core.content.ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()
                locIcon?.setTint(android.graphics.Color.BLUE)
                locationMarker.icon = locIcon"""

content = content.replace(target_loc, replacement_loc)

target_dest = """                val destMarker = Marker(mapView)
                destMarker.position = destinationGeoPoint
                destMarker.title = destination
                destMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)"""
replacement_dest = """                val destMarker = Marker(mapView)
                destMarker.position = destinationGeoPoint
                destMarker.title = destination
                destMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                val destIcon = androidx.core.content.ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()
                destIcon?.setTint(android.graphics.Color.RED)
                destMarker.icon = destIcon"""

content = content.replace(target_dest, replacement_dest)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
