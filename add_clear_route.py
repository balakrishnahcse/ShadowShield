import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

clear_route_fn = """
    fun clearRoute() {
        _originLatLng.value = null
        _origin.value = ""
        _destinationLatLng.value = null
        _destination.value = ""
        _routePoints.value = emptyList()
        _totalJourneyDistance.value = 0.0
        _routeDistance.value = ""
        _routeEta.value = ""
        _routeSteps.value = emptyList()
        _routeStepText.value = ""
        _routeStepSubtext.value = ""
    }

    fun selectOriginPlace"""

content = content.replace("    fun selectOriginPlace", clear_route_fn)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
