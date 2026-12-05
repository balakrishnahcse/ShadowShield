import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

osrm_fetch = """private fun fetchDirections(origin: LatLng, destination: LatLng) {
        currentStepIndex = 0
        lastSpokenStepIndex = -1
        viewModelScope.launch {
            try {
                val mode = when(_travelMode.value) {
                    "foot" -> "foot"
                    "car" -> "car"
                    "bike" -> "bike"
                    else -> "foot"
                }
                
                val url = "https://router.project-osrm.org/route/v1/$mode/${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}?overview=full&steps=true"
                val response = com.example.network.OsmRetrofitClient.osrmService.getRouteOsrm(url)
                
                if (response.routes.isNotEmpty()) {
                    val route = response.routes[0]
                    _routePoints.value = decodePolyline(route.geometry)
                    
                    val distanceKm = route.distance / 1000.0
                    val durationMin = Math.round(route.duration / 60.0).toInt()
                    
                    if (!_isJourneyActive.value) {
                        _totalJourneyDistance.value = distanceKm
                    }
                    
                    _routeDistance.value = String.format("%.1f km", distanceKm)
                    _routeEta.value = "$durationMin min"
                    
                    if (route.legs.isNotEmpty() && route.legs[0].steps.isNotEmpty()) {
                        val firstStep = route.legs[0].steps[0]
                        _routeStepText.value = firstStep.maneuver.modifier ?: firstStep.maneuver.type
                        _routeStepSubtext.value = "${Math.round(firstStep.distance)}m"
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "OSRM fetch failed", e)
            }
        }
    }"""

content = re.sub(r'private fun fetchDirections\(origin: LatLng, destination: LatLng\).*?catch \(e: Exception\) \{\s*Log.e\("SafeWalk", "Maps API fetch failed", e\)\s*_apiErrorMessage\.value = "Google API Error: Check API Key in Secrets"\s*\}\s*\}\s*\}', osrm_fetch, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
