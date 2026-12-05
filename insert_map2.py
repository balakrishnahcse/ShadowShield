import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

pattern = r'        Box\(modifier = Modifier\.fillMaxSize\(\)\.padding\(paddingValues\)\) \{\n\s*// Map removed as requested\n\s*// Top Search Cards'
replacement = """        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng ?: location?.let { com.google.android.gms.maps.model.LatLng(it.latitude, it.longitude) },
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destinationName,
                recenterTrigger = 0,
                safetyPois = safetyPois
            )
            // Top Search Cards"""

content = re.sub(pattern, replacement, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
