import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

origin_target = """        viewModelScope.launch {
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
                        displayName = pred.description,
                        placeId = 0L,
                        lat = "",
                        lon = ""
                    )
                }
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to search origin places", e)
            }
        }"""

origin_replacement = """        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.osmApi.searchNominatim(query = query, limit = 5)
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to search origin places", e)
            }
        }"""
content = content.replace(origin_target, origin_replacement)

places_target = """        viewModelScope.launch {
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
                        displayName = pred.description,
                        placeId = 0L,
                        lat = "",
                        lon = ""
                    )
                }
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to search places", e)
            }
        }"""

places_replacement = """        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.osmApi.searchNominatim(query = query, limit = 5)
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to search places", e)
            }
        }"""
content = content.replace(places_target, places_replacement)

sel_origin_target = """        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                // Actually need place details to get lat/lon, but for now we just clear
                // If it's a real place search we'd call Place Details API
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceDetails(
                    placeId = "place_id", // Fake
                    apiKey = apiKey
                )
                if (response.result != null) {
                    val loc = response.result.geometry.location
                    _originGeoPoint.value = org.osmdroid.util.GeoPoint(loc.lat, loc.lng)
                    _origin.value = primaryText.split(",")[0]
                    _originSearchResults.value = emptyList()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to get origin details", e)
            }
        }"""

sel_origin_replacement = """        _originGeoPoint.value = if (lat.isNotEmpty() && lon.isNotEmpty()) org.osmdroid.util.GeoPoint(lat.toDouble(), lon.toDouble()) else null
        _origin.value = primaryText.split(",")[0]
        _originSearchResults.value = emptyList()"""

content = content.replace(sel_origin_target, sel_origin_replacement)

sel_dest_target = """        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getPlaceDetails(
                    placeId = "place_id", // Fake
                    apiKey = apiKey
                )
                if (response.result != null) {
                    val loc = response.result.geometry.location
                    _destinationGeoPoint.value = org.osmdroid.util.GeoPoint(loc.lat, loc.lng)
                    _destination.value = primaryText.split(",")[0]
                    _placesSearchResults.value = emptyList()
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to get place details", e)
            }
        }"""

sel_dest_replacement = """        _destinationGeoPoint.value = if (lat.isNotEmpty() && lon.isNotEmpty()) org.osmdroid.util.GeoPoint(lat.toDouble(), lon.toDouble()) else null
        _destination.value = primaryText.split(",")[0]
        _placesSearchResults.value = emptyList()
        updateRoute()"""

content = content.replace(sel_dest_target, sel_dest_replacement)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

