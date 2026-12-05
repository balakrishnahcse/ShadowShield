import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Replace fetchDirections
old_directions = r'    private fun fetchDirections\(origin: LatLng, destination: LatLng\) \{.*?        \}'
new_directions = """    private fun fetchDirections(origin: LatLng, destination: LatLng) {
        currentStepIndex = 0
        lastSpokenStepIndex = -1
        viewModelScope.launch {
            try {
                val mode = when(_travelMode.value) {
                    "foot" -> "walking"
                    "car" -> "driving"
                    "bike" -> "bicycling"
                    else -> "walking"
                }
                
                val originStr = "${origin.latitude},${origin.longitude}"
                val destStr = "${destination.latitude},${destination.longitude}"
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getDirections(
                    origin = originStr,
                    destination = destStr,
                    mode = mode,
                    apiKey = apiKey
                )
                
                if (response.routes.isNotEmpty()) {
                    val route = response.routes[0]
                    _routePoints.value = decodePolyline(route.overviewPolyline.points)
                    
                    if (route.legs.isNotEmpty()) {
                        val leg = route.legs[0]
                        val distanceText = leg.distance.text
                        val durationText = leg.duration.text
                        
                        val km = leg.distance.value / 1000.0
                        if (!_isJourneyActive.value) {
                            _totalJourneyDistance.value = km
                        }
                        
                        _routeDistance.value = distanceText
                        _routeEta.value = durationText
                        
                        // Fake a single OsrmStep for compatibility with the rest of the ViewModel
                        // or just set text directly
                        _routeStepText.value = "Head towards destination"
                        _routeStepSubtext.value = distanceText
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Maps API fetch failed", e)
            }
        }
    }"""
content = re.sub(old_directions, new_directions, content, flags=re.DOTALL)

# Replace fetchNearbyEmergency
old_emergency = r'    private fun fetchNearbyEmergency\(location: LatLng\) \{.*?        \}'
new_emergency = """    private fun fetchNearbyEmergency(location: LatLng) {
        viewModelScope.launch {
            try {
                val locStr = "${location.latitude},${location.longitude}"
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                val res = com.example.network.MapsRetrofitClient.mapsApiService.getNearbyPlaces(
                    location = locStr,
                    radius = 3000,
                    type = "hospital",
                    apiKey = apiKey
                )
                
                val mapped = res.results.map {
                    com.example.network.NominatimResult(
                        lat = it.geometry.location.lat.toString(),
                        lon = it.geometry.location.lng.toString(),
                        displayName = it.name,
                        type = it.types.firstOrNull() ?: "hospital"
                    )
                }
                _nearbyEmergencyPlaces.value = mapped
            } catch (e: Exception) {
                Log.e("SafeWalk", "Maps Nearby API fetch failed", e)
            }
        }
    }"""
content = re.sub(old_emergency, new_emergency, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
