import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add setTravelMode
content = content.replace('    fun setDestination(dest: String) {', '    fun setTravelMode(mode: String) {\n        _travelMode.value = mode\n        updateRoute()\n    }\n\n    fun setDestination(dest: String) {')

# Patch fetchDirections
old_fetch = 'val url = "https://router.project-osrm.org/route/v1/foot/${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}?overview=full&geometries=polyline&steps=true"'
new_fetch = 'val mode = _travelMode.value\n                val url = "https://router.project-osrm.org/route/v1/$mode/${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}?overview=full&geometries=polyline&steps=true"'

content = content.replace(old_fetch, new_fetch)

# Need to fix the ETA/Distance setting inside fetchDirections to be Total Journey Distance initially, and remaining later?
# In fetchDirections: 
old_distance = """                    val km = route.distance / 1000.0
                    val minutes = (route.duration / 60.0).toInt().coerceAtLeast(1)
                    _routeDistance.value = String.format("%.1f km", km)
                    _routeEta.value = "$minutes min" """
new_distance = """                    val km = route.distance / 1000.0
                    val minutes = (route.duration / 60.0).toInt().coerceAtLeast(1)
                    if (!_isJourneyActive.value) {
                        _totalJourneyDistance.value = km
                    }
                    _routeDistance.value = String.format("%.1f km", km)
                    _routeEta.value = "$minutes min" """
content = content.replace(old_distance, new_distance)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
