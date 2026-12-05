import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Fix currentSpeed calculation to not be multiplied twice and handle accuracy
new_location_callback = """
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    _currentLocation.value = location
                    val speed = if (location.hasSpeed() && location.accuracy < 50f) location.speed * 3.6f else 0f
                    _currentSpeed.value = speed
                    
                    // Update remaining distance locally based on polyline progress
                    if (_isJourneyActive.value && _routePoints.value.isNotEmpty()) {
                        val remainingDist = calculateRemainingDistance(location, _routePoints.value)
                        _routeDistance.value = String.format("%.1f km", remainingDist)
                        
                        // Recalculate ETA roughly based on average speed or just ratio
                        val totalDist = _totalJourneyDistance.value
                        if (totalDist > 0.1 && remainingDist > 0) {
                            // Extract original ETA in minutes
                            val originalEta = _routeEta.value.filter { it.isDigit() }.toIntOrNull() ?: 0
                            val newEta = (originalEta * (remainingDist / totalDist)).toInt()
                            _routeEta.value = "$newEta min"
                        }
                    }
                }
            }
        }
"""

content = re.sub(r'locationCallback = object : LocationCallback\(\).*?_currentSpeed\.value = speed\n\s*\}\n\s*\}\n\s*\}', new_location_callback.strip(), content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
