import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

old_search_origin = """    fun searchOriginPlaces(query: String) {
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
                Log.e("SafeWalk", "Maps autocomplete failed", e)
            }
        }
    }"""

new_search_origin = """    fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query)
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Nominatim Origin API failed", e)
            }
        }
    }"""

old_select_origin = """    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                
                // For Google Maps API, lat holds placeId from our searchPlaces hack
                val placeId = lat
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceDetails(
                    placeId = placeId,
                    apiKey = apiKey
                )
                
                val loc = response.result?.geometry?.location
                if (loc != null) {
                    _originLatLng.value = com.google.android.gms.maps.model.LatLng(loc.lat, loc.lng)
                    _origin.value = primaryText.split(",")[0]
                    _originSearchResults.value = emptyList()
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Maps details failed", e)
            }
        }
    }"""

new_select_origin = """    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        viewModelScope.launch {
            try {
                val latD = lat.toDoubleOrNull()
                val lonD = lon.toDoubleOrNull()
                if (latD != null && lonD != null) {
                    _originLatLng.value = LatLng(latD, lonD)
                    _origin.value = primaryText.split(",")[0]
                    _originSearchResults.value = emptyList()
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "selectOriginPlace failed", e)
            }
        }
    }"""

content = content.replace(old_search_origin, new_search_origin)
content = content.replace(old_select_origin, new_select_origin)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
