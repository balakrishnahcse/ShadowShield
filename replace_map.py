import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Replace AndroidView with GoogleMapView
google_map_call = """            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destination,
                recenterTrigger = 0
            )"""

content = re.sub(r'            // Map\n            AndroidView\(\n                factory = \{ ctx ->\n                    MapView\(ctx\).*?\n                    mapView.invalidate\(\)\n                \}\n            \)', google_map_call, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

