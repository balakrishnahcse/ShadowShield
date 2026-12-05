import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

target = 'com.example.utils.GeoUtils.isLocationOnPath(latLng, _routePoints.value, true, DEVIATION_THRESHOLD_METERS)'
replacement = 'com.example.utils.GeoUtils.isLocationOnPath(latLng, _routePoints.value, DEVIATION_THRESHOLD_METERS)'
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
