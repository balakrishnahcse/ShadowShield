import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# We need to add state for POIs and a function to fetch them
poi_state = """    private val _safetyPois = MutableStateFlow<List<com.example.network.OverpassElement>>(emptyList())
    val safetyPois: StateFlow<List<com.example.network.OverpassElement>> = _safetyPois
"""

if "_safetyPois" not in content:
    content = content.replace("val _placesSearchResults = MutableStateFlow", poi_state + "\n    private val _placesSearchResults = MutableStateFlow")

poi_fetch_fn = """
    private var lastPoiFetchLoc: android.location.Location? = null

    fun checkAndFetchPois(location: android.location.Location) {
        val lastLoc = lastPoiFetchLoc
        if (lastLoc == null || lastLoc.distanceTo(location) > 1000) {
            lastPoiFetchLoc = location
            fetchSafetyPois(location.latitude, location.longitude)
        }
    }

    private fun fetchSafetyPois(lat: Double, lon: Double) {
        viewModelScope.launch {
            try {
                val query = "[out:json];(node[\\\"amenity\\\"~\\\"hospital|police|school\\\"](around:2000, $lat, $lon););out;"
                val response = com.example.network.OsmRetrofitClient.nominatimService.overpassSearch(query)
                _safetyPois.value = response.elements
            } catch (e: Exception) {
                android.util.Log.e("SafeWalk", "Failed to fetch POIs", e)
            }
        }
    }
"""
if "fun checkAndFetchPois" not in content:
    content = content.replace("fun searchPlaces", poi_fetch_fn + "\n    fun searchPlaces")

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
