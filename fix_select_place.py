import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

origin_pattern = r'fun selectOriginPlace\(primaryText: String, lat: String, lon: String\) \{.*?_originSearchResults\.value = emptyList\(\)\s*updateRoute\(\)\s*\}\s*\}'
origin_replacement = """fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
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
                Log.e("SafeWalk", "Failed to get place details", e)
            }
        }
    }"""
content = re.sub(origin_pattern, origin_replacement, content, flags=re.DOTALL)

dest_pattern = r'fun selectDestinationPlace\(primaryText: String, lat: String, lon: String\) \{.*?_placesSearchResults\.value = emptyList\(\)\s*updateRoute\(\)\s*\}\s*\}'
dest_replacement = """fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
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
                    _destinationLatLng.value = com.google.android.gms.maps.model.LatLng(loc.lat, loc.lng)
                    _destination.value = primaryText.split(",")[0]
                    _placesSearchResults.value = emptyList()
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Failed to get place details", e)
            }
        }
    }"""
content = re.sub(dest_pattern, dest_replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
