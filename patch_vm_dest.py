import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

old_reached = """    private fun reachedDestination() {
        _isJourneyActive.value = false
        journeyTimerJob?.cancel()
        _safetyLevel.value = "Destination Reached"
        _routeDistance.value = "Reached"
        _routeEta.value = "Done"
        _routeStepText.value = "You have arrived safely."
        _routeStepSubtext.value = ""
        clearFirebaseSafeWalk()

        val message = "SHADOWSHIELD ALERT: I have safely reached my destination (${_destination.value})! Safe Walk monitoring has ended successfully."
        sendSosSms(message)

        viewModelScope.launch {
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Destination Reached",
                description = "Safely arrived at ${_destination.value}."
            )
            historyDao.insertHistory(alert)
        }
    }"""

new_reached = """    private fun reachedDestination() {
        if (!_isDestinationReached.value) {
            _isDestinationReached.value = true
            _safetyLevel.value = "Destination Reached"
            _routeStepText.value = "You have arrived safely."
            _routeStepSubtext.value = ""
            
            val message = "SHADOWSHIELD ALERT: I have safely reached my destination (${_destination.value})! Safe Walk monitoring has ended successfully."
            sendSosSms(message)

            viewModelScope.launch {
                val alert = AlertHistory(
                    timestamp = System.currentTimeMillis(),
                    type = "Destination Reached",
                    description = "Safely arrived at ${_destination.value}."
                )
                historyDao.insertHistory(alert)
            }
        }
    }"""

content = content.replace(old_reached, new_reached)

# Also fix the call inside startJourneyLoop
old_call = """                        if (distToDest[0] < 50.0) { // Reached within 50 meters
                            reachedDestination()
                            break
                        }"""
new_call = """                        if (distToDest[0] < 50.0) { // Reached within 50 meters
                            reachedDestination()
                        }"""
content = content.replace(old_call, new_call)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
