import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add _origin
content = re.sub(r'    private val _destination = MutableStateFlow\("742 Evergreen Terrace"\)',
                 r'    private val _origin = MutableStateFlow("")\n    val origin: StateFlow<String> = _origin\n    private val _destination = MutableStateFlow("")', content)

# Add _originLatLng
content = re.sub(r'    private val _destinationLatLng = MutableStateFlow<LatLng\?>\(null\)',
                 r'    private val _originLatLng = MutableStateFlow<LatLng?>(null)\n    val originLatLng: StateFlow<LatLng?> = _originLatLng\n    private val _destinationLatLng = MutableStateFlow<LatLng?>(null)', content)

# Update updateRoute
update_route_replacement = """    private fun updateRoute() {
        val start = _originLatLng.value ?: return
        val end = _destinationLatLng.value ?: return"""
content = re.sub(r'    private fun updateRoute\(\) \{\n        val start = _currentLocation\.value \?: return\n        val end = _destinationLatLng\.value \?: return', update_route_replacement, content)

# Add selectOriginPlace function before selectDestinationPlace
select_origin_str = """
    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        viewModelScope.launch {
            try {
                val latD = lat.toDoubleOrNull()
                val lonD = lon.toDoubleOrNull()
                if (latD != null && lonD != null) {
                    _originLatLng.value = LatLng(latD, lonD)
                    _origin.value = primaryText
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "selectOriginPlace failed", e)
            }
        }
    }

    fun selectDestinationPlace"""

content = content.replace("    fun selectDestinationPlace", select_origin_str)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
