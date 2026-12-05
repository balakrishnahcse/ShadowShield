import os, re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

photon_logic = """    fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                var url = "https://photon.komoot.io/api/?q=${android.net.Uri.encode(query)}&limit=10"
                val loc = _currentLocation.value
                if (loc != null) {
                    url += "&lat=${loc.latitude}&lon=${loc.longitude}"
                }
                
                val response = com.example.network.OsmRetrofitClient.osrmService.searchPhoton(url)
                
                val results = response.features.map { feature ->
                    val props = feature.properties
                    val name = props.name ?: ""
                    val city = props.city ?: props.state ?: ""
                    val displayName = if (city.isNotEmpty() && city != name) "$name, $city" else name
                    com.example.network.NominatimResult(
                        placeId = props.osmId ?: 0L,
                        lat = feature.geometry.coordinates[1].toString(),
                        lon = feature.geometry.coordinates[0].toString(),
                        displayName = displayName,
                        type = "",
                        placeClass = ""
                    )
                }.filter { it.displayName.isNotEmpty() }
                
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Place search failed", e)
            }
        }
    }"""

content = re.sub(r'fun searchPlaces\(query: String\)\s*\{(?:[^{}]|\{(?:[^{}]|\{[^{}]*\})*\})*\}', photon_logic, content)

photon_origin_logic = """    fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                var url = "https://photon.komoot.io/api/?q=${android.net.Uri.encode(query)}&limit=10"
                val loc = _currentLocation.value
                if (loc != null) {
                    url += "&lat=${loc.latitude}&lon=${loc.longitude}"
                }
                
                val response = com.example.network.OsmRetrofitClient.osrmService.searchPhoton(url)
                
                val results = response.features.map { feature ->
                    val props = feature.properties
                    val name = props.name ?: ""
                    val city = props.city ?: props.state ?: ""
                    val displayName = if (city.isNotEmpty() && city != name) "$name, $city" else name
                    com.example.network.NominatimResult(
                        placeId = props.osmId ?: 0L,
                        lat = feature.geometry.coordinates[1].toString(),
                        lon = feature.geometry.coordinates[0].toString(),
                        displayName = displayName,
                        type = "",
                        placeClass = ""
                    )
                }.filter { it.displayName.isNotEmpty() }
                
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Origin search failed", e)
            }
        }
    }"""

content = re.sub(r'fun searchOriginPlaces\(query: String\)\s*\{(?:[^{}]|\{(?:[^{}]|\{[^{}]*\})*\})*\}', photon_origin_logic, content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

