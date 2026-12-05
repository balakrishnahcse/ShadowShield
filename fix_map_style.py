import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

# Remove mapStyleOptions and add mapType explicitly
content = content.replace("properties = MapProperties(isMyLocationEnabled = hasLocationPermission, mapStyleOptions = MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark)),", 
                          "properties = MapProperties(isMyLocationEnabled = hasLocationPermission, mapType = com.google.maps.android.compose.MapType.NORMAL),")

# Make sure imports are correct
if "com.google.maps.android.compose.MapType" not in content:
    content = content.replace("import com.google.maps.android.compose.MapProperties", "import com.google.maps.android.compose.MapType\nimport com.google.maps.android.compose.MapProperties")

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
