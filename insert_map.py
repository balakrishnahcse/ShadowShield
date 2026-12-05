import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Insert state collection
target1 = """    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsStateWithLifecycle()
    
    val originSearchResults by mainViewModel.originSearchResults.collectAsStateWithLifecycle()"""

replacement1 = """    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsStateWithLifecycle()
    val safetyPois by mainViewModel.safetyPois.collectAsStateWithLifecycle()
    
    val originSearchResults by mainViewModel.originSearchResults.collectAsStateWithLifecycle()"""

content = content.replace(target1, replacement1)

# Insert GoogleMapView
target2 = """        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            // Map removed as requested
            // Top Search Cards"""

replacement2 = """        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng ?: location?.let { com.google.android.gms.maps.model.LatLng(it.latitude, it.longitude) },
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destinationName,
                recenterTrigger = 0,
                safetyPois = safetyPois
            )
            // Top Search Cards"""

content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
