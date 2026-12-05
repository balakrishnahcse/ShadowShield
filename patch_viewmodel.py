import os

with open('viewmodel.txt', 'r') as f:
    content = f.read()

# 1. Imports
content = content.replace('import android.telephony.SmsManager', 'import android.telephony.SmsManager\nimport android.speech.tts.TextToSpeech\nimport java.util.Locale')

# 2. Add TTS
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
    
    private var lastSpokenStepIndex = -1
    private var currentStepIndex = 0
    private fun speakManeuver(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }
"""
content = content.replace('class MainViewModel(application: Application) : AndroidViewModel(application) {', 'class MainViewModel(application: Application) : AndroidViewModel(application) {\n' + tts_init)

# 3. Handle Origin Search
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
        if (lat.isNotEmpty() && lon.isNotEmpty()) {
            _originLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
            _origin.value = primaryText
        } else {
            _originLatLng.value = null
            _origin.value = ""
        }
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

    fun searchPlaces(query: String) {"""
content = content.replace('    fun searchPlaces(query: String) {', search_origin)

# 4. Fix selectDestinationPlace
old_select = """    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        _destinationLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
        _destination.value = primaryText
        _placesSearchResults.value = emptyList()
        
        val currentLoc = _currentLocation.value
        if (currentLoc != null) {
            fetchDirections(LatLng(currentLoc.latitude, currentLoc.longitude), _destinationLatLng.value!!)
            fetchNearbyEmergency(_destinationLatLng.value!!)
        }
    }"""
new_select = """    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        _destinationLatLng.value = LatLng(lat.toDouble(), lon.toDouble())
        _destination.value = primaryText
        _placesSearchResults.value = emptyList()
        updateRoute()
    }"""
content = content.replace(old_select, new_select)

# 5. Fix fetchDirections to reset indices
content = content.replace('private fun fetchDirections(origin: LatLng, destination: LatLng) {', 'private fun fetchDirections(origin: LatLng, destination: LatLng) {\n        currentStepIndex = 0\n        lastSpokenStepIndex = -1')

# 6. Insert navigation tracking logic
tracking_logic = """                    // Route Navigation & Voice
                    val steps = _routeSteps.value
                    if (steps.isNotEmpty() && currentStepIndex + 1 < steps.size) {
                        val nextStep = steps[currentStepIndex + 1]
                        val maneuver = nextStep.maneuver
                        val loc = maneuver.location
                        if (loc != null && loc.size >= 2) {
                            val maneuverLat = loc[1]
                            val maneuverLon = loc[0]
                            val distToManeuver = distanceBetween(currentLoc.latitude, currentLoc.longitude, maneuverLat, maneuverLon)
                            
                            if (distToManeuver < 100.0 && lastSpokenStepIndex != currentStepIndex + 1) {
                                lastSpokenStepIndex = currentStepIndex + 1
                                val dir = maneuver.modifier ?: ""
                                val action = maneuver.type
                                val turnText = "In ${distToManeuver.toInt()} meters, $action $dir"
                                speakManeuver(turnText.replace("none", "").replace("  ", " ").trim())
                            }
                            if (distToManeuver < 20.0) {
                                currentStepIndex++
                                _routeStepText.value = "${maneuver.type.capitalize()} ${maneuver.modifier ?: ""} on ${nextStep.name.ifEmpty { "path" }}"
                                _routeStepSubtext.value = String.format("%.1f mi", nextStep.distance * 0.000621371)
                            }
                        }
                    }

                    // 5. Check if destination reached"""
content = content.replace('// 5. Check if destination reached', tracking_logic)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

