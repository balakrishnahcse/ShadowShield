import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Remove the OsmRetrofitClient import/usages and replace with MapsRetrofitClient
# Also we need to fix the imports
content = content.replace("import com.example.model.LatLng", "import com.google.android.gms.maps.model.LatLng")

# Replace fetchDirections
new_fetch_directions = """
    private fun fetchDirections(origin: LatLng, destination: LatLng) {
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
                        
                        _routeStepText.value = "Head towards destination"
                        _routeStepSubtext.value = distanceText
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Maps API fetch failed", e)
            }
        }
    }
"""
content = re.sub(r'    private fun fetchDirections\(origin: LatLng, destination: LatLng\).*?        }\n    }', new_fetch_directions.strip(), content, flags=re.DOTALL)

# Replace fetchNearbyEmergency to use getNearbyPlaces (just keep it or remove it, we don't need to display them necessarily, but if we do, use Google's)
new_fetch_nearby = """
    private fun fetchNearbyEmergency(location: LatLng) {
        // Disabled for now as per instructions (not explicitly requested to show hospitals on map)
    }
"""
content = re.sub(r'    private fun fetchNearbyEmergency\(location: LatLng\).*?        }\n    }', new_fetch_nearby.strip(), content, flags=re.DOTALL)

# Replace searchPlaces with Place Autocomplete
new_search_places = """
    fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                val loc = _currentLocation.value
                val locStr = if (loc != null) "${loc.latitude},${loc.longitude}" else null
                
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceAutocomplete(
                    input = query,
                    apiKey = apiKey,
                    location = locStr
                )
                
                val results = response.predictions.map { pred ->
                    com.example.network.NominatimResult(
                        placeId = 0L, // Will store placeId in lat for now, or just use it differently
                        lat = pred.placeId, // Store placeId here temporarily
                        lon = "",
                        displayName = pred.description,
                        type = "google_place",
                        placeClass = ""
                    )
                }
                
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Google Places API failed", e)
            }
        }
    }
"""
content = re.sub(r'    fun searchPlaces\(query: String\).*?        }\n    }', new_search_places.strip(), content, flags=re.DOTALL)

# Select Place Details
new_select_place = """
    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        if (lon.isEmpty()) { // It's a Google Place ID stored in lat
            viewModelScope.launch {
                try {
                    val apiKey = com.example.BuildConfig.MAPS_API_KEY
                    val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceDetails(
                        placeId = lat,
                        apiKey = apiKey
                    )
                    response.result?.geometry?.location?.let { loc ->
                        _destinationLatLng.value = LatLng(loc.lat, loc.lng)
                        _destination.value = primaryText.split(",")[0]
                        _placesSearchResults.value = emptyList()
                        updateRoute()
                    }
                } catch (e: Exception) {
                    Log.e("SafeWalk", "Place details failed", e)
                }
            }
        } else {
            _destinationLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
            _destination.value = primaryText
            _placesSearchResults.value = emptyList()
            updateRoute()
        }
    }
"""
content = re.sub(r'    fun selectDestinationPlace\(primaryText: String, lat: String, lon: String\).*?        updateRoute\(\)\n    }', new_select_place.strip(), content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
