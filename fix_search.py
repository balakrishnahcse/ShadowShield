import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

nominatim_search = """    fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query)
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Nominatim API failed", e)
            }
        }
    }"""

content = re.sub(r'fun searchPlaces\(query: String\) \{.*?(?=\n\s*fun setTravelMode)', nominatim_search, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
