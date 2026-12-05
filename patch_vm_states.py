import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

new_states = """
    private val _travelMode = MutableStateFlow("foot")
    val travelMode: StateFlow<String> = _travelMode
    
    private val _distanceTravelled = MutableStateFlow(0.0)
    val distanceTravelled: StateFlow<Double> = _distanceTravelled
    
    private val _journeyTimeSeconds = MutableStateFlow(0L)
    val journeyTimeSeconds: StateFlow<Long> = _journeyTimeSeconds
    
    private val _isDestinationReached = MutableStateFlow(false)
    val isDestinationReached: StateFlow<Boolean> = _isDestinationReached
    
    private val _totalJourneyDistance = MutableStateFlow(0.0)
    val totalJourneyDistance: StateFlow<Double> = _totalJourneyDistance
"""

content = content.replace('    private val _originLatLng = MutableStateFlow<LatLng?>(null)\n    val originLatLng: StateFlow<LatLng?> = _originLatLng', '    private val _originLatLng = MutableStateFlow<LatLng?>(null)\n    val originLatLng: StateFlow<LatLng?> = _originLatLng\n' + new_states)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
