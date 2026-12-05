import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add state
state_addition = """    var hasLocationPermission by remember { mutableStateOf(false) }
    var mapType by remember { mutableStateOf(com.google.maps.android.compose.MapType.NORMAL) }"""
content = re.sub(r'    var hasLocationPermission by remember \{ mutableStateOf\(false\) \}', state_addition, content)

# Pass mapType to GoogleMapView
google_map_call_old = """            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destination,
                recenterTrigger = 0
            )"""
google_map_call_new = """            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destination,
                recenterTrigger = 0,
                mapType = mapType
            )
            
            // Map Type Toggle Button
            androidx.compose.material3.FloatingActionButton(
                onClick = { 
                    mapType = if (mapType == com.google.maps.android.compose.MapType.NORMAL) {
                        com.google.maps.android.compose.MapType.HYBRID
                    } else {
                        com.google.maps.android.compose.MapType.NORMAL
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .offset(y = (-40).dp),
                containerColor = DarkSurface,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Layers, contentDescription = "Toggle Map Type")
            }"""
content = content.replace(google_map_call_old, google_map_call_new)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

