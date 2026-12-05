import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

poi_old = """        // Draw Safety POIs
        safetyPois.forEach { poi ->
            val tags = poi.tags ?: emptyMap()
            val name = tags["name"] ?: tags["amenity"]?.capitalize() ?: "Safety Point"
            val amenity = tags["amenity"]
            
            // Simplified logic to show distinct title. In a real app we'd use custom Marker icons based on amenity type.
            MarkerInfoWindow(
                state = MarkerState(position = LatLng(poi.lat, poi.lon)),
                title = name,
                snippet = tags["addr:street"] ?: amenity
            ) { marker ->
                Column(
                    modifier = Modifier
                        .background(Color(0xFF16263B), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(marker.title ?: "", color = Color(0xFFF2B84B), fontSize = 16.sp)
                    Text(marker.snippet ?: "", color = Color(0xFFEAF0F6), fontSize = 12.sp)
                }
            }
        }"""

poi_new = """        // Draw Safety POIs
        safetyPois.forEach { poi ->
            val tags = poi.tags ?: emptyMap()
            val name = tags["name"] ?: tags["amenity"]?.replaceFirstChar { it.uppercase() } ?: "Safety Point"
            val amenity = tags["amenity"]
            
            val iconHue = when(amenity) {
                "hospital", "clinic" -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_RED
                "police" -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE
                "school", "university", "college" -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_ORANGE
                else -> com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_VIOLET
            }
            
            MarkerInfoWindow(
                state = MarkerState(position = LatLng(poi.lat, poi.lon)),
                title = name,
                snippet = tags["addr:street"] ?: amenity,
                icon = com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(iconHue)
            ) { marker ->
                Column(
                    modifier = Modifier
                        .background(Color(0xFF16263B), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(marker.title ?: "", color = Color(0xFFF2B84B), fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(marker.snippet ?: "", color = Color(0xFFEAF0F6), fontSize = 12.sp)
                }
            }
        }"""

content = content.replace(poi_old, poi_new)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
