import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Replace searchPlaces
search_places_replacement = """
    fun searchPlaces(query: String) {
        if (query.length < 3) {
            _placesSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val results = com.example.network.OsmRetrofitClient.nominatimService.searchNominatim(query = query)
                _placesSearchResults.value = results
            } catch (e: Exception) {
                Log.e("SafeWalk", "Nominatim API failed", e)
            }
        }
    }
"""
content = re.sub(r'fun searchPlaces\(query: String\) \{.*?(?=\n    fun setTravelMode)', search_places_replacement, content, flags=re.DOTALL)

# Replace selectDestinationPlace
select_dest_replacement = """
    fun selectDestinationPlace(primaryText: String, lat: String, lon: String) {
        viewModelScope.launch {
            try {
                val latD = lat.toDoubleOrNull()
                val lonD = lon.toDoubleOrNull()
                if (latD != null && lonD != null) {
                    _destinationLatLng.value = LatLng(latD, lonD)
                    _destination.value = primaryText
                    updateRoute()
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "selectDestinationPlace failed", e)
            }
        }
    }
"""
content = re.sub(r'fun selectDestinationPlace\(primaryText: String, lat: String, lon: String\) \{.*?(?=\n    private fun updateRoute)', select_dest_replacement, content, flags=re.DOTALL)

# Replace updateRoute implementation to use OSRM
update_route_replacement = """
    private fun updateRoute() {
        val start = _currentLocation.value ?: return
        val end = _destinationLatLng.value ?: return
        
        viewModelScope.launch {
            try {
                // OSRM expects longitude,latitude
                val url = "https://router.project-osrm.org/route/v1/driving/${start.longitude},${start.latitude};${end.longitude},${end.latitude}?overview=full&geometries=polyline&steps=true"
                val response = com.example.network.OsmRetrofitClient.osrmService.getRouteOsrm(url)
                
                if (response.code == "Ok" && response.routes.isNotEmpty()) {
                    val route = response.routes.first()
                    
                    // Decode polyline (requires PolyUtil from maps-utils, we have it)
                    _routePoints.value = PolyUtil.decode(route.geometry)
                    
                    val distKm = route.distance / 1000.0
                    _totalJourneyDistance.value = distKm
                    _routeDistance.value = String.format("%.1f km", distKm)
                    
                    val durationMin = (route.duration / 60.0).toInt()
                    _routeEta.value = "$durationMin min"
                    
                    if (route.legs.isNotEmpty() && route.legs.first().steps.isNotEmpty()) {
                        val firstStep = route.legs.first().steps.first()
                        val maneuverStr = "${firstStep.maneuver.type} ${firstStep.maneuver.modifier ?: ""}".trim()
                        _routeStepText.value = maneuverStr.ifEmpty { "Proceed on route" }
                        _routeStepSubtext.value = String.format("%.1f km", firstStep.distance / 1000.0)
                    } else {
                        _routeStepText.value = "Head to destination"
                        _routeStepSubtext.value = ""
                    }
                }
            } catch (e: Exception) {
                Log.e("SafeWalk", "OSRM API failed", e)
            }
        }
    }
"""
content = re.sub(r'private fun updateRoute\(\) \{.*?(?=\n    fun startJourney)', update_route_replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

