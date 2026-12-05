import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Define the new logic to inject
new_logic = """    // --- PRODUCTION SAFE WALK NAVIGATION & MONITORING ---
    private var journeyTimerJob: kotlinx.coroutines.Job? = null
    private var locationShareJob: kotlinx.coroutines.Job? = null
    private var lastLocationForMovement: Location? = null
    private var lastMovementTime: Long = 0L
    private var deviationWarningCount = 0
    
    private val _routePoints = MutableStateFlow<List<LatLng>>(emptyList())
    val routePoints: StateFlow<List<LatLng>> = _routePoints

    private val _routeSteps = MutableStateFlow<List<com.example.network.Step>>(emptyList())
    val routeSteps: StateFlow<List<com.example.network.Step>> = _routeSteps

    private val _destinationLatLng = MutableStateFlow<LatLng?>(null)
    val destinationLatLng: StateFlow<LatLng?> = _destinationLatLng
    
    private val _placesSearchResults = MutableStateFlow<List<com.google.android.libraries.places.api.model.AutocompletePrediction>>(emptyList())
    val placesSearchResults: StateFlow<List<com.google.android.libraries.places.api.model.AutocompletePrediction>> = _placesSearchResults
    
    private val _nearbyEmergencyPlaces = MutableStateFlow<List<com.example.network.PlaceResult>>(emptyList())
    val nearbyEmergencyPlaces: StateFlow<List<com.example.network.PlaceResult>> = _nearbyEmergencyPlaces
    
    private val _currentSpeed = MutableStateFlow("0.0 mph")
    val currentSpeed: StateFlow<String> = _currentSpeed

    private val _isFallDetectedDuringJourney = MutableStateFlow(false)

    fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        val app = getApplication<Application>() as com.example.ShadowShieldApplication
        if (!::placesClient.isInitialized) {
            if (com.google.android.libraries.places.api.Places.isInitialized()) {
                placesClient = com.google.android.libraries.places.api.Places.createClient(app)
            } else {
                return
            }
        }
        val request = com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest.builder()
            .setQuery(query)
            .build()
            
        placesClient.findAutocompletePredictions(request).addOnSuccessListener { response ->
            _placesSearchResults.value = response.autocompletePredictions
        }.addOnFailureListener {
            Log.e("SafeWalk", "Place search failed", it)
        }
    }

    private lateinit var placesClient: com.google.android.libraries.places.api.net.PlacesClient

    fun selectDestinationPlace(placeId: String, primaryText: String) {
        val app = getApplication<Application>() as com.example.ShadowShieldApplication
        if (!::placesClient.isInitialized) {
            placesClient = com.google.android.libraries.places.api.Places.createClient(app)
        }
        
        val placeFields = listOf(com.google.android.libraries.places.api.model.Place.Field.LAT_LNG, com.google.android.libraries.places.api.model.Place.Field.NAME)
        val request = com.google.android.libraries.places.api.net.FetchPlaceRequest.newInstance(placeId, placeFields)
        
        placesClient.fetchPlace(request).addOnSuccessListener { response ->
            val place = response.place
            _destinationLatLng.value = place.latLng
            _destination.value = place.name ?: primaryText
            _placesSearchResults.value = emptyList()
            
            // Fetch route
            val currentLoc = _currentLocation.value
            if (currentLoc != null && place.latLng != null) {
                fetchDirections(LatLng(currentLoc.latitude, currentLoc.longitude), place.latLng!!)
                fetchNearbyEmergency(place.latLng!!)
            }
        }.addOnFailureListener {
            Log.e("SafeWalk", "Place fetch failed", it)
        }
    }
    
    fun setDestination(dest: String) {
        _destination.value = dest
    }

    private fun fetchDirections(origin: LatLng, destination: LatLng) {
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                val response = com.example.network.MapsRetrofitClient.directionsService.getDirections(
                    "${origin.latitude},${origin.longitude}",
                    "${destination.latitude},${destination.longitude}",
                    apiKey
                )
                
                if (response.routes.isNotEmpty()) {
                    val route = response.routes[0]
                    val points = com.google.maps.android.PolyUtil.decode(route.overviewPolyline.points)
                    _routePoints.value = points
                    
                    if (route.legs.isNotEmpty()) {
                        val leg = route.legs[0]
                        _routeDistance.value = leg.distance.text
                        _routeEta.value = leg.duration.text
                        _routeSteps.value = leg.steps
                        if (leg.steps.isNotEmpty()) {
                            _routeStepText.value = android.text.Html.fromHtml(leg.steps[0].htmlInstructions, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
                            _routeStepSubtext.value = leg.steps[0].distance.text
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "Directions fetch failed", e)
            }
        }
    }
    
    private fun fetchNearbyEmergency(location: LatLng) {
        viewModelScope.launch {
            try {
                val apiKey = com.example.BuildConfig.MAPS_API_KEY
                val types = listOf("hospital", "police", "gas_station")
                val allResults = mutableListOf<com.example.network.PlaceResult>()
                for (type in types) {
                    val response = com.example.network.MapsRetrofitClient.directionsService.getNearbyPlaces(
                        "${location.latitude},${location.longitude}",
                        3000, // 3km radius
                        type,
                        apiKey
                    )
                    allResults.addAll(response.results.take(3)) // Take top 3 of each
                }
                _nearbyEmergencyPlaces.value = allResults
            } catch (e: Exception) {
                Log.e("SafeWalk", "Nearby places fetch failed", e)
            }
        }
    }

    fun startJourney(dest: String) {
        val finalDest = dest.trim().ifEmpty { "Selected Destination" }
        _destination.value = finalDest
        _isJourneyActive.value = true
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        _isFallDetectedDuringJourney.value = false
        
        lastMovementTime = System.currentTimeMillis()
        lastLocationForMovement = _currentLocation.value

        viewModelScope.launch {
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Safe Walk Started",
                description = "Started monitored Safe Walk journey to $finalDest."
            )
            historyDao.insertHistory(alert)
            
            // Create Firebase Document for real-time tracking
            val currentLoc = _currentLocation.value
            val firestore = FirebaseFirestore.getInstance()
            val auth = FirebaseAuth.getInstance()
            auth.currentUser?.uid?.let { uid ->
                val trackData = hashMapOf(
                    "destination" to finalDest,
                    "startTime" to System.currentTimeMillis(),
                    "active" to true,
                    "lastLat" to (currentLoc?.latitude ?: 0.0),
                    "lastLng" to (currentLoc?.longitude ?: 0.0),
                    "status" to "SAFE"
                )
                try {
                    firestore.collection("users").doc(uid)
                        .collection("safe_walks").doc("current")
                        .set(trackData).await()
                } catch (e: Exception) {
                    Log.e("SafeWalk", "Firestore update failed", e)
                }
            }
        }

        startJourneyLoop()
    }

    private fun startJourneyLoop() {
        journeyTimerJob?.cancel()
        journeyTimerJob = viewModelScope.launch {
            while (_isJourneyActive.value) {
                kotlinx.coroutines.delay(5000L) // check every 5 seconds
                
                val currentLoc = _currentLocation.value
                
                // 1. Check for Fall Detection integration
                if (_isSosActive.value && !_isFallDetectedDuringJourney.value) {
                    _isFallDetectedDuringJourney.value = true
                    _safetyLevel.value = "CRITICAL - FALL DETECTED"
                    updateFirebaseStatus("EMERGENCY - FALL DETECTED")
                }
                
                if (currentLoc != null) {
                    // 2. Speed Indicator
                    val speedMph = (currentLoc.speed * 2.23694f).coerceAtLeast(0f)
                    _currentSpeed.value = String.format("%.1f mph", speedMph)

                    // 3. Movement / Inactivity Detection
                    val lastLoc = lastLocationForMovement
                    if (lastLoc == null) {
                        lastLocationForMovement = currentLoc
                        lastMovementTime = System.currentTimeMillis()
                    } else {
                        val distance = FloatArray(1)
                        Location.distanceBetween(
                            lastLoc.latitude, lastLoc.longitude,
                            currentLoc.latitude, currentLoc.longitude,
                            distance
                        )
                        if (distance[0] > 10.0) { // user moved > 10 meters
                            lastLocationForMovement = currentLoc
                            lastMovementTime = System.currentTimeMillis()
                        }
                    }
                    
                    val inactiveDuration = System.currentTimeMillis() - lastMovementTime
                    // If speed is basically zero (< 0.5 m/s) and inactive for 180 seconds (3 mins)
                    if (speedMph < 1.0f && inactiveDuration >= 180000L && !_showMovementPrompt.value && !_isFallDetectedDuringJourney.value) {
                        _showMovementPrompt.value = true
                        _movementPromptSeconds.value = 30
                        _safetyLevel.value = "Warning - Unexpected Stop"
                    }
                    
                    // 4. Route Deviation Detection
                    if (_routePoints.value.isNotEmpty()) {
                        val isLocationOnPath = com.google.maps.android.PolyUtil.isLocationOnPath(
                            LatLng(currentLoc.latitude, currentLoc.longitude), 
                            _routePoints.value, 
                            true, 
                            100.0 // 100 meters tolerance
                        )
                        if (!isLocationOnPath) {
                            deviationWarningCount++
                            if (deviationWarningCount >= 3 && !_showDeviationWarning.value && !_isFallDetectedDuringJourney.value) { // Off route for 15+ seconds
                                _showDeviationWarning.value = true
                                _deviationWarningSeconds.value = 30
                                _safetyLevel.value = "Warning - Route Deviation"
                            }
                        } else {
                            deviationWarningCount = 0
                            if (!_showDeviationWarning.value && !_showMovementPrompt.value && !_isFallDetectedDuringJourney.value) {
                                _safetyLevel.value = "High"
                            }
                        }
                    }
                    
                    // 5. Check if destination reached
                    val destLatLng = _destinationLatLng.value
                    if (destLatLng != null) {
                        val distToDest = FloatArray(1)
                        Location.distanceBetween(
                            currentLoc.latitude, currentLoc.longitude,
                            destLatLng.latitude, destLatLng.longitude,
                            distToDest
                        )
                        if (distToDest[0] < 50.0) { // Reached within 50 meters
                            reachedDestination()
                            break
                        }
                    }
                    
                    // 6. Update Firebase location continuously
                    updateFirebaseLocation(currentLoc)
                }

                // Handle Prompts Countdown
                if (_showMovementPrompt.value) {
                    val currentSecs = _movementPromptSeconds.value
                    if (currentSecs > 0) {
                        _movementPromptSeconds.value = currentSecs - 1
                    } else {
                        _showMovementPrompt.value = false
                        triggerManualSOS()
                        updateFirebaseStatus("EMERGENCY - UNRESPONSIVE (INACTIVITY)")
                    }
                }

                if (_showDeviationWarning.value) {
                    val currentSecs = _deviationWarningSeconds.value
                    if (currentSecs > 0) {
                        _deviationWarningSeconds.value = currentSecs - 1
                    } else {
                        _showDeviationWarning.value = false
                        sendDeviationUrgentSms()
                        updateFirebaseStatus("EMERGENCY - UNRESPONSIVE (DEVIATION)")
                    }
                }
            }
        }
    }
    
    private suspend fun updateFirebaseLocation(location: Location) {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.uid?.let { uid ->
            try {
                FirebaseFirestore.getInstance().collection("users").doc(uid)
                    .collection("safe_walks").doc("current")
                    .update(
                        "lastLat", location.latitude,
                        "lastLng", location.longitude,
                        "lastUpdated", System.currentTimeMillis()
                    ).await()
            } catch (e: Exception) {
                // Handle or ignore if document doesn't exist
            }
        }
    }
    
    private suspend fun updateFirebaseStatus(status: String) {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.uid?.let { uid ->
            try {
                FirebaseFirestore.getInstance().collection("users").doc(uid)
                    .collection("safe_walks").doc("current")
                    .update("status", status).await()
            } catch (e: Exception) {}
        }
    }
    
    private fun clearFirebaseSafeWalk() {
        viewModelScope.launch {
            val auth = FirebaseAuth.getInstance()
            auth.currentUser?.uid?.let { uid ->
                try {
                    FirebaseFirestore.getInstance().collection("users").doc(uid)
                        .collection("safe_walks").doc("current")
                        .update("active", false, "status", "COMPLETED").await()
                } catch (e: Exception) {}
            }
        }
    }

    private fun reachedDestination() {
        _isJourneyActive.value = false
        journeyTimerJob?.cancel()
        _safetyLevel.value = "Destination Reached"
        _routeDistance.value = "Reached"
        _routeEta.value = "Done"
        _routeStepText.value = "You have arrived safely."
        _routeStepSubtext.value = ""
        clearFirebaseSafeWalk()

        val message = "SHADOWSHIELD ALERT: I have safely reached my destination (${_destination.value})! Safe Walk monitoring has ended successfully."
        
        viewModelScope.launch {
            val contactList = contactsDao.getAllContacts().first()
            for (contact in contactList) {
                try {
                    val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        getApplication<Application>().getSystemService(android.telephony.SmsManager::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        android.telephony.SmsManager.getDefault()
                    }
                    smsManager?.sendTextMessage(contact.phoneNumber, null, message, null, null)
                } catch (e: Exception) {
                    Log.e("SafeWalk", "Failed to send safety SMS", e)
                }
            }
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Safe Walk Completed",
                description = "Successfully completed Safe Walk journey to ${_destination.value}."
            )
            historyDao.insertHistory(alert)
        }
        
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(getApplication(), "Destination reached! 'Reached Safely' message sent to contacts.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun simulateDeviation() {
        if (_isJourneyActive.value) {
            _showDeviationWarning.value = true
            _deviationWarningSeconds.value = 15
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(getApplication(), "Start a journey first.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun simulateUnexpectedStop() {
        if (_isJourneyActive.value) {
            _showMovementPrompt.value = true
            _movementPromptSeconds.value = 15
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(getApplication(), "Start a journey first.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun respondToMovementPrompt(isSafe: Boolean) {
        _showMovementPrompt.value = false
        if (isSafe) {
            lastMovementTime = System.currentTimeMillis()
            _safetyLevel.value = "High"
            viewModelScope.launch {
                val alert = AlertHistory(
                    timestamp = System.currentTimeMillis(),
                    type = "Safety Verified",
                    description = "User confirmed safety after inactivity prompt."
                )
                historyDao.insertHistory(alert)
                updateFirebaseStatus("SAFE (Verified Inactivity)")
            }
        } else {
            triggerManualSOS()
            viewModelScope.launch { updateFirebaseStatus("EMERGENCY - REQUESTED HELP (INACTIVITY)") }
        }
    }

    fun respondToDeviationPrompt(isSafe: Boolean) {
        _showDeviationWarning.value = false
        if (isSafe) {
            _safetyLevel.value = "High"
            deviationWarningCount = 0
            viewModelScope.launch {
                val alert = AlertHistory(
                    timestamp = System.currentTimeMillis(),
                    type = "Safety Verified",
                    description = "User confirmed safety after route deviation prompt."
                )
                historyDao.insertHistory(alert)
                updateFirebaseStatus("SAFE (Verified Deviation)")
            }
        } else {
            sendDeviationUrgentSms()
            viewModelScope.launch { updateFirebaseStatus("EMERGENCY - REQUESTED HELP (DEVIATION)") }
        }
    }

    private fun sendDeviationUrgentSms() {
        _safetyLevel.value = "CRITICAL"
        val currentLoc = _currentLocation.value
        val mapsLink = if (currentLoc != null) "https://google.com/maps?q=${currentLoc.latitude},${currentLoc.longitude}" else "Location Unavailable"
        val message = "SHADOWSHIELD ALERT: Significant route deviation detected during Safe Walk to ${_destination.value}. User is unresponsive! Latest location: $mapsLink"
        
        viewModelScope.launch {
            val contactList = contactsDao.getAllContacts().first()
            for (contact in contactList) {
                try {
                    val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        getApplication<Application>().getSystemService(android.telephony.SmsManager::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        android.telephony.SmsManager.getDefault()
                    }
                    smsManager?.sendTextMessage(contact.phoneNumber, null, message, null, null)
                } catch (e: Exception) {
                    Log.e("SafeWalk", "Failed to send urgent SMS", e)
                }
            }
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Deviation Emergency Alert",
                description = "Sent urgent SMS to contacts due to unverified route deviation."
            )
            historyDao.insertHistory(alert)
        }
    }

    fun endJourneyManual() {
        _isJourneyActive.value = false
        journeyTimerJob?.cancel()
        _safetyLevel.value = "Unknown (Ended manually)"
        _routeDistance.value = "-- mi"
        _routeEta.value = "-- min"
        _routeStepText.value = "Journey ended"
        _routeStepSubtext.value = ""
        _routePoints.value = emptyList()
        _destinationLatLng.value = null
        clearFirebaseSafeWalk()

        viewModelScope.launch {
            val alert = AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Safe Walk Cancelled",
                description = "User ended the monitored journey to ${_destination.value} manually."
            )
            historyDao.insertHistory(alert)
        }
    }
}
"""

start_marker = "// --- Safe Walk Monitored Journey Logic ---"
end_marker = "fun setDestination(dest: String) {"

# We want to replace from start_marker up to the end of the class '}' which is after setDestination
# Actually, the file ends with setDestination function then '}'

pattern = re.compile(re.escape(start_marker) + r".*?" + re.escape(end_marker) + r".*?}", re.DOTALL)
result = pattern.sub(new_logic, content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(result)
print("Replaced Safe Walk Logic!")
