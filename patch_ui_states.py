import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

new_states = """    val nearbyEmergencyPlaces by mainViewModel.nearbyEmergencyPlaces.collectAsState()
    val travelMode by mainViewModel.travelMode.collectAsState()
    val distanceTravelled by mainViewModel.distanceTravelled.collectAsState()
    val journeyTimeSeconds by mainViewModel.journeyTimeSeconds.collectAsState()
    val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()
"""

content = content.replace('    val nearbyEmergencyPlaces by mainViewModel.nearbyEmergencyPlaces.collectAsState()', new_states)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
