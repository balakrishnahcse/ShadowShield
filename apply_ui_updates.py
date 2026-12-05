import os, re

# 1. Update OsmApi.kt
with open('app/src/main/java/com/example/network/OsmApi.kt', 'r') as f:
    content = f.read()
content = content.replace(
    'val modifier: String? = null',
    'val modifier: String? = null,\n    val location: List<Double>? = null'
)
with open('app/src/main/java/com/example/network/OsmApi.kt', 'w') as f:
    f.write(content)

# 2. Update MainViewModel.kt
with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add currentStepIndex
content = content.replace('private var lastSpokenStepIndex = -1', 'private var currentStepIndex = 0\n    private var lastSpokenStepIndex = -1')
content = content.replace('lastSpokenStepIndex = -1', 'lastSpokenStepIndex = -1\n        currentStepIndex = 0')

# Update route tracking in startJourneyLoop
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

# 3. Update SafeRouteScreen.kt
with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Replace the search UI with From and To
ui_old = """                // Search Bar
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = destinationInput,
                            onValueChange = { 
                                destinationInput = it
                                mainViewModel.searchPlaces(it)
                            },
                            label = { Text("Destination") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            trailingIcon = {
                                if (destinationInput.isNotEmpty()) {
                                    IconButton(onClick = { 
                                        destinationInput = ""
                                        mainViewModel.searchPlaces("")
                                    }) { Icon(Icons.Default.Close, contentDescription = "Clear") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            enabled = !isJourneyActive
                        )
                        
                        // Search Results Dropdown
                        if (searchResults.isNotEmpty() && !isJourneyActive) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).heightIn(max = 200.dp)) {
                                items(searchResults) { prediction ->
                                    val primaryText = prediction.displayName.split(",")[0]
                                    val secondaryText = prediction.displayName
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            mainViewModel.selectDestinationPlace(primaryText, prediction.lat, prediction.lon)
                                        }.padding(16.dp)
                                    ) {
                                        Text(primaryText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                        Text(secondaryText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }"""

ui_new = """                // Search Bar
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        var activeSearchField by remember { mutableStateOf("none") }
                        
                        // Origin Input
                        OutlinedTextField(
                            value = mainViewModel.origin.collectAsState().value,
                            onValueChange = { 
                                activeSearchField = "origin"
                                mainViewModel.searchOriginPlaces(it)
                                if (it.isEmpty()) mainViewModel.selectOriginPlace("", "", "")
                            },
                            label = { Text("From") },
                            placeholder = { Text("Current Location") },
                            leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            enabled = !isJourneyActive
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Destination Input
                        OutlinedTextField(
                            value = destinationInput,
                            onValueChange = { 
                                destinationInput = it
                                activeSearchField = "destination"
                                mainViewModel.searchPlaces(it)
                            },
                            label = { Text("To (Destination)") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            trailingIcon = {
                                if (destinationInput.isNotEmpty()) {
                                    IconButton(onClick = { 
                                        destinationInput = ""
                                        mainViewModel.searchPlaces("")
                                    }) { Icon(Icons.Default.Close, contentDescription = "Clear") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            enabled = !isJourneyActive
                        )
                        
                        // Search Results Dropdown
                        val originSearchResults by mainViewModel.originSearchResults.collectAsState()
                        if (activeSearchField == "origin" && originSearchResults.isNotEmpty() && !isJourneyActive) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).heightIn(max = 200.dp)) {
                                items(originSearchResults) { prediction ->
                                    val primaryText = prediction.displayName.split(",")[0]
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            mainViewModel.selectOriginPlace(primaryText, prediction.lat, prediction.lon)
                                        }.padding(16.dp)
                                    ) {
                                        Text(primaryText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                        Text(prediction.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    HorizontalDivider()
                                }
                            }
                        } else if (activeSearchField == "destination" && searchResults.isNotEmpty() && !isJourneyActive) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).heightIn(max = 200.dp)) {
                                items(searchResults) { prediction ->
                                    val primaryText = prediction.displayName.split(",")[0]
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            mainViewModel.selectDestinationPlace(primaryText, prediction.lat, prediction.lon)
                                        }.padding(16.dp)
                                    ) {
                                        Text(primaryText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                        Text(prediction.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }"""
content = content.replace(ui_old, ui_new)

# Speedometer styling
speed_old = """                            val speedFloat = currentSpeed.toFloatOrNull() ?: 0f
                            Text("Speed: ${String.format("%.1f mph", speedFloat * 2.23694f)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)"""
speed_new = """                            val speedFloat = currentSpeed
                            val mph = speedFloat * 2.23694f
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(String.format("%.0f", mph), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("mph", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                            }"""
content = content.replace(speed_old, speed_new)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

