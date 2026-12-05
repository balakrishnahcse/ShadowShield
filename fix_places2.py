import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Replace searchOriginPlaces
content = re.sub(
    r'fun searchOriginPlaces.*?_originSearchResults\.value = emptyList\(\)\s*return\s*}\s*viewModelScope\.launch \{.*?\n\s*\}\s*\}',
    '''fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query, limit = 5)
                _originSearchResults.value = results
            } catch (e: Exception) {
                android.util.Log.e("SafeWalk", "Autocomplete API failed", e)
            }
        }
    }''',
    content,
    flags=re.DOTALL
)

# Replace searchPlaces
content = re.sub(
    r'fun searchPlaces.*?_placesSearchResults\.value = emptyList\(\)\s*return\s*}\s*viewModelScope\.launch \{.*?\n\s*\}\s*\}',
    '''fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query, limit = 5)
                _placesSearchResults.value = results
            } catch (e: Exception) {
                android.util.Log.e("SafeWalk", "Autocomplete API failed", e)
            }
        }
    }''',
    content,
    flags=re.DOTALL
)

# Replace selectOriginPlace
content = re.sub(
    r'fun selectOriginPlace.*?_originSearchResults\.value = emptyList\(\)\s*\}',
    '''fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        _originGeoPoint.value = if (lat.isNotEmpty() && lon.isNotEmpty()) org.osmdroid.util.GeoPoint(lat.toDouble(), lon.toDouble()) else null
        _origin.value = primaryText.split(",")[0]
        _originSearchResults.value = emptyList()
    }''',
    content,
    flags=re.DOTALL
)

# Replace selectDestinationPlace
content = re.sub(
    r'fun selectDestinationPlace.*?_placesSearchResults\.value = emptyList\(\)\s*updateRoute\(\)\s*\}',
    '''fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        _destinationGeoPoint.value = if (lat.isNotEmpty() && lon.isNotEmpty()) org.osmdroid.util.GeoPoint(lat.toDouble(), lon.toDouble()) else null
        _destination.value = primaryText.split(",")[0]
        _placesSearchResults.value = emptyList()
        updateRoute()
    }''',
    content,
    flags=re.DOTALL
)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
