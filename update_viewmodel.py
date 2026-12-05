import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add PolyUtil import
import_statement = "import com.google.maps.android.PolyUtil\nimport kotlin.math.*\n"
content = re.sub(r'import com.google.android.gms.maps.model.LatLng', import_statement + 'import com.google.android.gms.maps.model.LatLng', content)

# Add properties for deviation and inactivity
props = """
    private var lastLocationTime = 0L
    private var lastLocationPoint: Location? = null
    
    val isRouteDeviationWarning = MutableStateFlow(false)
    val isInactiveWarning = MutableStateFlow(false)
    
    // Safety Thresholds
    private val DEVIATION_THRESHOLD_METERS = 50.0 // 50 meters
    private val INACTIVITY_TIME_MS = 60000L // 60 seconds of no movement
"""

# Insert props after _isJourneyActive
content = re.sub(r'private val _isJourneyActive = MutableStateFlow\(false\)', r'private val _isJourneyActive = MutableStateFlow(false)' + props, content)

# Update location update logic
location_logic = """
                    // Inactivity and Deviation Checks
                    if (_isJourneyActive.value) {
                        val currentTime = System.currentTimeMillis()
                        
                        // Check Deviation
                        if (_routePoints.value.isNotEmpty()) {
                            val latLng = LatLng(location.latitude, location.longitude)
                            val isLocationOnPath = PolyUtil.isLocationOnPath(latLng, _routePoints.value, true, DEVIATION_THRESHOLD_METERS)
                            if (!isLocationOnPath) {
                                isRouteDeviationWarning.value = true
                            } else {
                                isRouteDeviationWarning.value = false
                            }
                        }
                        
                        // Check Inactivity
                        if (lastLocationPoint != null) {
                            val distanceMoved = location.distanceTo(lastLocationPoint!!)
                            if (distanceMoved < 5f && speed < 1f) {
                                if (currentTime - lastLocationTime > INACTIVITY_TIME_MS) {
                                    isInactiveWarning.value = true
                                }
                            } else {
                                lastLocationTime = currentTime
                                isInactiveWarning.value = false
                            }
                        } else {
                            lastLocationTime = currentTime
                        }
                        lastLocationPoint = location
                    }
"""

# Find where speed is calculated and insert the logic
content = re.sub(r'(_currentSpeed\.value = speed\n)', r'\1' + location_logic, content)

# Update startJourney to reset warnings
start_journey_logic = """
        isRouteDeviationWarning.value = false
        isInactiveWarning.value = false
        lastLocationTime = System.currentTimeMillis()
        lastLocationPoint = _currentLocation.value
"""
content = re.sub(r'(_isJourneyActive\.value = true\n)', r'\1' + start_journey_logic, content)

# Update endJourney to reset warnings
end_journey_logic = """
        isRouteDeviationWarning.value = false
        isInactiveWarning.value = false
"""
content = re.sub(r'(_isJourneyActive\.value = false\n)', r'\1' + end_journey_logic, content)


with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

