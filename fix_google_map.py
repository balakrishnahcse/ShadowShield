import re
with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()
# Replace OsmMapView back to GoogleMapView
content = content.replace("OsmMapView(", "GoogleMapView(")
with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
