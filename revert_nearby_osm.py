import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# 6. fetchNearbyEmergency
nearby_old = r'private fun fetchNearbyEmergency\(location: LatLng\) \{.*?(?=\n\s*fun updateRoute)'
nearby_new = """private fun fetchNearbyEmergency(location: LatLng) {
        viewModelScope.launch {
            try {
                // Overpass API query for hospitals nearby (radius ~3000m)
                val query = "[out:json];node(around:3000,${location.latitude},${location.longitude})[amenity=hospital];out 5;"
                val res = com.example.network.OsmRetrofitClient.overpassService.overpassSearch(query)
                
                val mapped = res.elements.map {
                    com.example.network.NominatimResult(
                        placeId = it.id,
                        lat = it.lat.toString(),
                        lon = it.lon.toString(),
                        displayName = it.tags["name"] ?: "Hospital",
                        type = "hospital",
                        placeClass = "amenity"
                    )
                }
                _nearbyEmergency.value = mapped
            } catch (e: Exception) {
                Log.e("SafeWalk", "Overpass API fetch failed", e)
            }
        }
    }"""
content = re.sub(nearby_old, nearby_new, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

