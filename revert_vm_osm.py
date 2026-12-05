import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# 1. searchPlaces
search_dest_old = r'fun searchPlaces\(query: String\) \{.*?(?=\n\s*fun setTravelMode)'
search_dest_new = """fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                // Nominatim API: OpenStreetMap autocomplete
                val url = "https://nominatim.openstreetmap.org/search?q=$query&format=json&limit=5"
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchPlaces(url)
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Autocomplete failed", e)
            }
        }
    }"""
content = re.sub(search_dest_old, search_dest_new, content, flags=re.DOTALL)

# 2. searchOriginPlaces
search_origin_old = r'fun searchOriginPlaces\(query: String\) \{.*?(?=\n\s*fun selectOriginPlace)'
search_origin_new = """fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                // Nominatim API: OpenStreetMap autocomplete
                val url = "https://nominatim.openstreetmap.org/search?q=$query&format=json&limit=5"
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchPlaces(url)
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Autocomplete failed", e)
            }
        }
    }"""
content = re.sub(search_origin_old, search_origin_new, content, flags=re.DOTALL)

# 3. fetchDirections
fetch_old = r'private fun fetchDirections\(origin: LatLng, destination: LatLng\) \{.*?(?=\n\s*private fun fetchNearbyEmergency)'
fetch_new = """private fun fetchDirections(origin: LatLng, destination: LatLng) {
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
content = re.sub(fetch_old, fetch_new, content, flags=re.DOTALL)

# 4. selectOriginPlace
sel_orig_old = r'fun selectOriginPlace\(primaryText: String, lat: String, lon: String\) \{.*?(?=\n\s*private fun updateRoute)'
sel_orig_new = """fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        if (lat.isNotEmpty() && lon.isNotEmpty()) {
            _originLatLng.value = com.google.android.gms.maps.model.LatLng(lat.toDouble(), lon.toDouble())
            _origin.value = primaryText.split(",")[0]
            _originSearchResults.value = emptyList()
            updateRoute()
        }
    }"""
content = re.sub(sel_orig_old, sel_orig_new, content, flags=re.DOTALL)

# 5. selectDestinationPlace
sel_dest_old = r'fun selectDestinationPlace\(primaryText: String, lat: String, lon: String\) \{.*?(?=\n\s*private fun fetchDirections)'
sel_dest_new = """fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        if (lat.isNotEmpty() && lon.isNotEmpty()) {
            _destinationLatLng.value = com.google.android.gms.maps.model.LatLng(lat.toDouble(), lon.toDouble())
            _destination.value = primaryText.split(",")[0]
            _placesSearchResults.value = emptyList()
            updateRoute()
        }
    }"""
content = re.sub(sel_dest_old, sel_dest_new, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

