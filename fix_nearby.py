import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

old_nearby = r'private fun fetchNearbyEmergency\(location: LatLng\) \{.*?(?=\n\s*fun updateRoute)'
new_nearby = """private fun fetchNearbyEmergency(location: LatLng) {
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                if (apiKey.isEmpty()) return@launch
                val response = com.example.network.MapsRetrofitClient.mapsApiService.getNearbyPlaces(
                    location = "${location.latitude},${location.longitude}",
                    radius = 3000,
                    type = "hospital",
                    apiKey = apiKey
                )
                val mapped = response.results.map {
                    com.example.network.NominatimResult(
                        placeId = 0,
                        lat = it.geometry.location.lat.toString(),
                        lon = it.geometry.location.lng.toString(),
                        displayName = it.name,
                        type = "hospital",
                        placeClass = "amenity"
                    )
                }
                _nearbyEmergency.value = mapped
            } catch (e: Exception) {
                Log.e("SafeWalk", "Nearby Places API failed", e)
            }
        }
    }"""

content = re.sub(old_nearby, new_nearby, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
