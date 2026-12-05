import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add journeyStartTime state
content = content.replace('    private var lastMovementTime: Long = 0', '    private var lastMovementTime: Long = 0\n    private var journeyStartTime: Long = 0')

# In startJourney
old_start = """    fun startJourney(dest: String) {
        val finalDest = dest.trim().ifEmpty { "Selected Destination" }
        _destination.value = finalDest
        _isJourneyActive.value = true
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        _isFallDetectedDuringJourney.value = false
        
        lastMovementTime = System.currentTimeMillis()"""

new_start = """    fun startJourney(dest: String) {
        val finalDest = dest.trim().ifEmpty { "Selected Destination" }
        _destination.value = finalDest
        _isJourneyActive.value = true
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        _isFallDetectedDuringJourney.value = false
        _distanceTravelled.value = 0.0
        _isDestinationReached.value = false
        journeyStartTime = System.currentTimeMillis()
        
        lastMovementTime = System.currentTimeMillis()"""

content = content.replace(old_start, new_start)

# In startJourneyLoop
old_loop = """                if (currentLoc != null) {
                    // 2. Speed Indicator
                    val speedMph = (currentLoc.speed * 2.23694f).coerceAtLeast(0f)
                    
                    // 3. Movement / Inactivity Detection
                    val lastLoc = lastLocationForMovement"""

new_loop = """                if (currentLoc != null) {
                    // Update Journey Time
                    _journeyTimeSeconds.value = (System.currentTimeMillis() - journeyStartTime) / 1000
                    
                    // 2. Speed Indicator (already using currentLoc.speed)
                    // _currentSpeed represents m/s, which will be converted to km/h in UI
                    
                    // 3. Movement / Inactivity Detection
                    val lastLoc = lastLocationForMovement"""

content = content.replace(old_loop, new_loop)

# Distance Travelled tracking
old_dist = """                        if (distance[0] > 10.0) { // user moved > 10 meters
                            lastLocationForMovement = currentLoc
                            lastMovementTime = System.currentTimeMillis()
                        }"""
new_dist = """                        if (distance[0] > 10.0) { // user moved > 10 meters
                            _distanceTravelled.value += (distance[0] / 1000.0)
                            lastLocationForMovement = currentLoc
                            lastMovementTime = System.currentTimeMillis()
                        }"""
content = content.replace(old_dist, new_dist)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
