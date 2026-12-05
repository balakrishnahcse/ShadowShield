import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Make sure GoogleMapView is not conditionally hidden by CanvasGridBackground
content = re.sub(
    r'if \(true\).*?GoogleMapView.*?\}\s*else\s*\{.*?CanvasGridBackground\(\)\s*\}',
    r'GoogleMapView(\n                    modifier = Modifier.fillMaxSize(),\n                    location = location,\n                    isJourneyActive = isJourneyActive,\n                    destinationLatLng = destinationLatLng,\n                    routePoints = routePoints,\n                    destination = destination,\n                    recenterTrigger = 0\n                )',
    content,
    flags=re.DOTALL
)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
