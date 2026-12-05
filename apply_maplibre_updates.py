import os, re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add TextToSpeech import
content = content.replace('import android.telephony.SmsManager', 'import android.telephony.SmsManager\nimport android.speech.tts.TextToSpeech\nimport java.util.Locale')

# Add TextToSpeech property and init
tts_init = """    private var tts: TextToSpeech? = null
    
    init {
        tts = TextToSpeech(application) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }
"""
content = re.sub(r'class MainViewModel.*?\{', 'class MainViewModel(application: Application) : AndroidViewModel(application) {\n' + tts_init, content)

# Replace speech logic inside fetchDirections or add a new method for it
speak_method = """    private var lastSpokenStepIndex = -1
    private fun speakManeuver(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }
"""
content = content.replace('private fun fetchDirections', speak_method + '\n    private fun fetchDirections')

# We need to update searchPlaces to handle origin/destination.
# Since it's simpler to just let SafeRouteScreen handle the UI and call different methods or pass a flag.
# Let's add searchOriginPlaces
search_origin = """    private val _originSearchResults = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())
    val originSearchResults: StateFlow<List<com.example.network.NominatimResult>> = _originSearchResults

    private val _origin = MutableStateFlow("")
    val origin: StateFlow<String> = _origin
    
    private val _originLatLng = MutableStateFlow<LatLng?>(null)
    val originLatLng: StateFlow<LatLng?> = _originLatLng

    fun searchOriginPlaces(query: String) {
        if (query.length < 3) {
            _originSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query)
                _originSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Origin search failed", e)
            }
        }
    }

    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        _originLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
        _origin.value = primaryText
        _originSearchResults.value = emptyList()
        updateRoute()
    }

    private fun updateRoute() {
        val dest = _destinationLatLng.value
        val orig = _originLatLng.value ?: _currentLocation.value?.let { LatLng(it.latitude, it.longitude) }
        if (dest != null && orig != null) {
            fetchDirections(orig, dest)
            fetchNearbyEmergency(dest)
        }
    }
"""
content = content.replace('fun searchPlaces(query: String)', search_origin + '\n    fun searchPlaces(query: String)')
# Update selectDestinationPlace to use updateRoute()
content = re.sub(r'fun selectDestinationPlace.*?fetchNearbyEmergency.*?\}', """    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        _destinationLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
        _destination.value = primaryText
        _placesSearchResults.value = emptyList()
        updateRoute()
    }""", content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

