import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

content = content.replace("MapProperties(isMyLocationEnabled = true)", "MapProperties(isMyLocationEnabled = true, mapStyleOptions = MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark))")

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
