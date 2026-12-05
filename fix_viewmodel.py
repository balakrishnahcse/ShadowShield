import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Update updateRoute()
old_route = r'private fun updateRoute\(\) \{\s*val dest = _destinationLatLng\.value\s*val orig = _originLatLng\.value \?: _currentLocation\.value\?\.let \{ LatLng\(it\.latitude, it\.longitude\) \}\s*if \(dest != null && orig != null\) \{\s*fetchDirections\(orig, dest\)\s*fetchNearbyEmergency\(dest\)\s*\}\s*\}'
new_route = """private fun updateRoute() {
        val dest = _destinationLatLng.value
        val orig = _originLatLng.value
        if (dest != null && orig != null) {
            fetchDirections(orig, dest)
            fetchNearbyEmergency(dest)
        }
    }"""
content = re.sub(old_route, new_route, content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
