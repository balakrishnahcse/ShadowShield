import os, re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# 1. In startJourneyLoop, Auto recalculate on deviation
old_deviation = """                    // 4. Route Deviation Detection
                    if (_routePoints.value.isNotEmpty()) {
                        val isLocationOnPath = isLocationOnPath(currentLoc, _routePoints.value, 100.0)
                        if (!isLocationOnPath) {
                            deviationWarningCount++
                            if (deviationWarningCount >= 3 && !_showDeviationWarning.value && !_isFallDetectedDuringJourney.value) { // Off route for 15+ seconds
                                _showDeviationWarning.value = true
                                _deviationWarningSeconds.value = 30
                                _safetyLevel.value = "Warning - Route Deviation"
                            }
                        } else {
                            deviationWarningCount = 0
                            if (!_showDeviationWarning.value && !_showMovementPrompt.value && !_isFallDetectedDuringJourney.value) {
                                _safetyLevel.value = "High"
                            }
                        }
                    }"""

new_deviation = """                    // 4. Route Deviation & Recalculation
                    if (_routePoints.value.isNotEmpty()) {
                        val isLocationOnPath = isLocationOnPath(currentLoc, _routePoints.value, 100.0)
                        if (!isLocationOnPath) {
                            deviationWarningCount++
                            if (deviationWarningCount == 1) { // Recalculate immediately on first deviation
                                updateRoute()
                            }
                            if (deviationWarningCount >= 6 && !_showDeviationWarning.value && !_isFallDetectedDuringJourney.value) { // Off route for 30+ seconds despite recalculation attempts
                                _showDeviationWarning.value = true
                                _deviationWarningSeconds.value = 30
                                _safetyLevel.value = "Warning - Route Deviation"
                            }
                        } else {
                            deviationWarningCount = 0
                            if (!_showDeviationWarning.value && !_showMovementPrompt.value && !_isFallDetectedDuringJourney.value) {
                                _safetyLevel.value = "High"
                            }
                            
                            // Periodically update ETA/Distance if we are still on path (every 30 secs)
                            if (System.currentTimeMillis() % 30000 < 5000) {
                                updateRoute()
                            }
                        }
                    }"""

content = content.replace(old_deviation, new_deviation)

# 2. Fix ETA to show remaining
# fetchDirections updates ETA, so periodic updateRoute() will update ETA!

# 3. Ensure startLocationUpdates is called when location permissions are granted.
# Done in MainActivity.

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
