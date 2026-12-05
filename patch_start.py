import os, re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

old_start = """    fun startJourney(dest: String) {
        val finalDest = dest.trim().ifEmpty { "Selected Destination" }
        _destination.value = finalDest
        _isJourneyActive.value = true
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        _isFallDetectedDuringJourney.value = false
        
        lastMovementTime = System.currentTimeMillis()
        lastLocationForMovement = _currentLocation.value

        viewModelScope.launch {"""

new_start = """    fun startJourney(dest: String) {
        val finalDest = dest.trim().ifEmpty { "Selected Destination" }
        _destination.value = finalDest
        _isJourneyActive.value = true
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        _isFallDetectedDuringJourney.value = false
        
        lastMovementTime = System.currentTimeMillis()
        lastLocationForMovement = _currentLocation.value
        
        updateRoute()

        viewModelScope.launch {"""
content = content.replace(old_start, new_start)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
