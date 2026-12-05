import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Update fetchDirections
fetch_old = r'private fun fetchDirections\(origin: LatLng, destination: LatLng\) \{.*?catch \(e: Exception\) \{\s*Log\.e\("SafeWalk", "OSRM fetch failed", e\)\s*\}\s*\}'
fetch_new = """private fun fetchDirections(origin: LatLng, destination: LatLng) {
        currentStepIndex = 0
        lastSpokenStepIndex = -1
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getDirections(
                    origin = "${origin.latitude},${origin.longitude}",
                    destination = "${destination.latitude},${destination.longitude}",
                    apiKey = apiKey,
                    mode = "driving" // Google Directions API (Driving mode) to calculate
                )
                if (response.routes.isNotEmpty()) {
                    val route = response.routes[0]
                    _routePoints.value = decodePolyline(route.overviewPolyline.points)
                    if (route.legs.isNotEmpty()) {
                        val leg = route.legs[0]
                        val distanceKm = leg.distance.value / 1000.0
                        if (!_isJourneyActive.value) {
                            _totalJourneyDistance.value = distanceKm
                        }
                        _routeDistance.value = String.format("%.1f km", distanceKm)
                        
                        // duration in hours and minutes e.g., "3 h 12 min" or "68 min"
                        val mins = leg.duration.value / 60
                        if (mins > 60) {
                            _routeEta.value = "${mins / 60} h ${mins % 60} min"
                        } else {
                            _routeEta.value = "$mins min"
                        }

                        if (leg.steps.isNotEmpty()) {
                            val firstStep = leg.steps[0]
                            val cleanInst = android.text.Html.fromHtml(firstStep.htmlInstructions, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
                            _routeStepText.value = cleanInst
                            _routeStepSubtext.value = firstStep.distance.text
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Directions API failed", e)
            }
        }
    }"""
content = re.sub(fetch_old, fetch_new, content, flags=re.DOTALL)

# Update searchPlaces (Destination)
search_dest_old = r'fun searchPlaces\(query: String\) \{.*?(?=\n\s*fun setTravelMode)'
search_dest_new = """fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                val locStr = _currentLocation.value?.let { "${it.latitude},${it.longitude}" }
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceAutocomplete(
                    input = query,
                    apiKey = apiKey,
                    location = locStr
                )
                val results = response.predictions.map { pred ->
                    com.example.network.NominatimResult(
                        placeId = 0L,
                        lat = pred.placeId, // Store placeId in lat for now, fetch details later
                        lon = "",
                        displayName = pred.description,
                        type = "",
                        placeClass = ""
                    )
                }
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Autocomplete API failed", e)
            }
        }
    }"""
content = re.sub(search_dest_old, search_dest_new, content, flags=re.DOTALL)


# Update searchOriginPlaces
search_origin_old = r'fun searchOriginPlaces\(query: String\) \{.*?(?=\n\s*fun selectOriginPlace)'
search_origin_new = """fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                val locStr = _currentLocation.value?.let { "${it.latitude},${it.longitude}" }
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceAutocomplete(
                    input = query,
                    apiKey = apiKey,
                    location = locStr
                )
                val results = response.predictions.map { pred ->
                    com.example.network.NominatimResult(
                        placeId = 0L,
                        lat = pred.placeId, // Store placeId in lat for now, fetch details later
                        lon = "",
                        displayName = pred.description,
                        type = "",
                        placeClass = ""
                    )
                }
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Autocomplete API failed", e)
            }
        }
    }"""
content = re.sub(search_origin_old, search_origin_new, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
