import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

missing_code = """
    fun searchPlaces(query: String) {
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
    }

    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        viewModelScope.launch {
            try {
                val latD = lat.toDoubleOrNull()
                val lonD = lon.toDoubleOrNull()
                if (latD != null && lonD != null) {
                    _destinationGeoPoint.value = org.osmdroid.util.GeoPoint(latD, lonD)
                    _destination.value = primaryText
                    updateRoute()
                }
            } catch (e: Exception) {
                android.util.Log.e("SafeWalk", "selectDestinationPlace failed", e)
            }
        }
    }

    private fun calculateRemainingDistance(loc: android.location.Location, points: List<org.osmdroid.util.GeoPoint>): Double {
        if (points.isEmpty()) return 0.0
        var minDist = Double.MAX_VALUE
        for (i in 0 until points.size - 1) {
            val dist = com.example.utils.GeoUtils.distanceToLine(org.osmdroid.util.GeoPoint(loc.latitude, loc.longitude), points[i], points[i+1])
            if (dist < minDist) minDist = dist
        }
        return minDist
    }

    private fun updateRoute() {
        val start = _originGeoPoint.value ?: _currentLocation.value?.let { org.osmdroid.util.GeoPoint(it.latitude, it.longitude) }
        val end = _destinationGeoPoint.value
        if (start != null && end != null) {
            viewModelScope.launch {
                try {
                    val mode = _travelMode.value
                    val url = "https://router.project-osrm.org/route/v1/$mode/${start.longitude},${start.latitude};${end.longitude},${end.latitude}?overview=full&geometries=polyline&steps=true"
                    val response = com.example.network.OsmRetrofitClient.osrmService.getRouteOsrm(url)
                    if (response.code == "Ok" && response.routes.isNotEmpty()) {
                        val route = response.routes.first()
                        _totalJourneyDistance.value = route.distance / 1000.0
                        _routeDistance.value = "%.1f km".format(route.distance / 1000.0)
                        _routeEta.value = "%.0f min".format(route.duration / 60.0)
                        _routePoints.value = com.example.utils.PolylineDecoder.decode(route.geometry, 5)
                        if (route.legs.isNotEmpty() && route.legs.first().steps.isNotEmpty()) {
                            _routeSteps.value = route.legs.first().steps
                            _routeStepText.value = _routeSteps.value.first().maneuver.type
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SafeWalk", "Failed to update route", e)
                }
            }
        }
    }

    fun startJourney(dest: String) {
        _isJourneyActive.value = true
        _destination.value = dest
        _safetyLevel.value = "High"
        _showMovementPrompt.value = false
        _showDeviationWarning.value = false
        deviationWarningCount = 0
        isRouteDeviationWarning.value = false
        isInactiveWarning.value = false
        lastLocationTime = System.currentTimeMillis()
        lastLocationPoint = _currentLocation.value
        
        journeyTimerJob = viewModelScope.launch {
            while (_isJourneyActive.value) {
                kotlinx.coroutines.delay(10000)
                val location = _currentLocation.value ?: continue
                val speed = _currentSpeed.value
                val currentTime = System.currentTimeMillis()
                
                // Deviation
                if (_routePoints.value.isNotEmpty()) {
                    val latLng = org.osmdroid.util.GeoPoint(location.latitude, location.longitude)
                    val isLocationOnPath = com.example.utils.GeoUtils.isLocationOnPath(latLng, _routePoints.value, DEVIATION_THRESHOLD_METERS)
                    if (!isLocationOnPath) {
                        isRouteDeviationWarning.value = true
                        _showDeviationWarning.value = true
                        _originGeoPoint.value = org.osmdroid.util.GeoPoint(location.latitude, location.longitude)
                        updateRoute()
                    } else {
                        isRouteDeviationWarning.value = false
                    }
                }
                
                // Inactivity
                if (lastLocationPoint != null) {
                    val distanceMoved = location.distanceTo(lastLocationPoint!!)
                    if (distanceMoved < 5f && speed < 1f) {
                        if (currentTime - lastLocationTime > INACTIVITY_TIME_MS) {
                            isInactiveWarning.value = true
                            _showMovementPrompt.value = true
                        }
                    } else {
                        lastLocationTime = currentTime
                        lastLocationPoint = location
                        isInactiveWarning.value = false
                        _showMovementPrompt.value = false
                    }
                }
                
                // Destination Reached
                val end = _destinationGeoPoint.value
                if (end != null) {
                    val endLoc = android.location.Location("").apply { latitude = end.latitude; longitude = end.longitude }
                    if (location.distanceTo(endLoc) < 50) {
                        reachedDestination()
                    }
                }
            }
        }
    }

    fun endJourneyManual() {
        _isJourneyActive.value = false
        journeyTimerJob?.cancel()
        _safetyLevel.value = "Unknown (Ended manually)"
        _routeDistance.value = "-- km"
        _routeEta.value = "-- min"
        _routeStepText.value = "Journey ended"
        _routeStepSubtext.value = ""
        _routePoints.value = emptyList()
        _destinationGeoPoint.value = null
        clearFirebaseSafeWalk()
        viewModelScope.launch {
            val alert = com.example.data.model.AlertHistory(
                timestamp = System.currentTimeMillis(),
                type = "Safe Walk Cancelled",
                description = "User ended the monitored journey to ${_destination.value} manually."
            )
            historyDao.insertHistory(alert)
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
    }
    
    fun simulateDeviation() {
        isRouteDeviationWarning.value = true
        _showDeviationWarning.value = true
    }
    
    fun simulateUnexpectedStop() {
        isInactiveWarning.value = true
        _showMovementPrompt.value = true
    }
    
    fun respondToMovementPrompt(isSafe: Boolean) {
        _showMovementPrompt.value = false
        if (isSafe) {
            lastLocationTime = System.currentTimeMillis()
            isInactiveWarning.value = false
        } else {
            triggerManualSOS()
        }
    }
    
    fun respondToDeviationPrompt(isSafe: Boolean) {
        _showDeviationWarning.value = false
        if (isSafe) {
            isRouteDeviationWarning.value = false
        } else {
            triggerManualSOS()
        }
    }
    
    fun retryGpsConnection() {
        stopLocationUpdates()
        startLocationUpdates()
    }
    
    private fun clearFirebaseSafeWalk() {
        // stub
    }
"""

# Find the last closing brace
last_brace_index = content.rfind('}')
if last_brace_index != -1:
    # insert just before the last brace
    content = content[:last_brace_index] + missing_code + "\n" + content[last_brace_index:]
    
with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

