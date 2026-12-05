import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Travel Mode Selection
travel_mode_ui = """                        // Travel Mode Selection
                        if (!isJourneyActive) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                FilterChip(
                                    selected = travelMode == "foot",
                                    onClick = { mainViewModel.setTravelMode("foot") },
                                    label = { Text("Walking") },
                                    leadingIcon = { Icon(Icons.Default.DirectionsWalk, contentDescription = null) }
                                )
                                FilterChip(
                                    selected = travelMode == "car",
                                    onClick = { mainViewModel.setTravelMode("car") },
                                    label = { Text("Driving") },
                                    leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) }
                                )
                                FilterChip(
                                    selected = travelMode == "bike",
                                    onClick = { mainViewModel.setTravelMode("bike") },
                                    label = { Text("Cycling") },
                                    leadingIcon = { Icon(Icons.Default.DirectionsBike, contentDescription = null) }
                                )
                            }
                        }

                        // Search Results Dropdown"""

content = content.replace('                        // Search Results Dropdown', travel_mode_ui)

# Update Bottom Panel UI
old_bottom_panel = """                // Bottom Panel
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .padding(24.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            val speedFloat = currentSpeed
                            Text("Speed: ${String.format("%.1f km/h", speedFloat * 3.6f)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(if (isJourneyActive) routeEta else "-- min", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isJourneyActive) routeDistance else "(0.0 km)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        
                        Row(
                            modifier = Modifier.background(if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .border(1.dp, if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(safetyLevel, style = MaterialTheme.typography.labelMedium, color = if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(12.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(if (isJourneyActive) Icons.Default.TurnRight else Icons.Default.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(if (isJourneyActive) routeStepText else "No journey in progress", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            Text(if (isJourneyActive) routeStepSubtext else "Enter destination to start", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { mainViewModel.triggerManualSOS() },
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                            contentPadding = PaddingValues(0.dp)
                        ) { Icon(Icons.Default.Emergency, contentDescription = "Emergency", modifier = Modifier.size(28.dp)) }
                        
                        Button(
                            onClick = { 
                                if (isJourneyActive) {
                                    mainViewModel.endJourneyManual()
                                } else {
                                    mainViewModel.startJourney(destinationInput)
                                }
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isJourneyActive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary, contentColor = if (isJourneyActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimary),
                            border = if (isJourneyActive) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)) else null
                        ) {
                            Icon(if (isJourneyActive) Icons.Default.StopCircle else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isJourneyActive) "End Journey" else "Start Journey", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }"""

new_bottom_panel = """                // Bottom Panel
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .padding(24.dp)
                ) {
                    if (isDestinationReached) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Reached", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Destination Reached", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Total Distance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(String.format("%.1f km", distanceTravelled), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Journey Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${journeyTimeSeconds / 60} min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { mainViewModel.endJourneyManual() },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("END SAFE WALK", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    } else {
                        if (isJourneyActive) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                val speedModeIcon = when(travelMode) {
                                    "car" -> Icons.Default.DirectionsCar
                                    "bike" -> Icons.Default.DirectionsBike
                                    else -> Icons.Default.DirectionsWalk
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(speedModeIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("${String.format("%.1f", currentSpeed * 3.6f)} km/h", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                }
                                
                                Row(
                                    modifier = Modifier.background(if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .border(1.dp, if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(safetyLevel, style = MaterialTheme.typography.labelMedium, color = if (safetyLevel.contains("High")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Text("Distance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(String.format("%.1f km", distanceTravelled), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Text("Remaining", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(routeDistance, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Text("ETA", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(routeEta, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Text("Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${journeyTimeSeconds / 60} min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            // Inactive State UI
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Route Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Distance: $routeDistance | ETA: $routeEta", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (isJourneyActive) {
                                Button(
                                    onClick = { mainViewModel.triggerManualSOS() },
                                    modifier = Modifier.size(56.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                                    contentPadding = PaddingValues(0.dp)
                                ) { Icon(Icons.Default.Emergency, contentDescription = "Emergency", modifier = Modifier.size(28.dp)) }
                            }
                            
                            Button(
                                onClick = { 
                                    if (isJourneyActive) {
                                        mainViewModel.endJourneyManual()
                                    } else {
                                        mainViewModel.startJourney(destinationInput)
                                    }
                                },
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isJourneyActive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary, 
                                    contentColor = if (isJourneyActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimary
                                ),
                                border = if (isJourneyActive) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)) else null
                            ) {
                                if (isJourneyActive) {
                                    Text("END SAFE WALK", style = MaterialTheme.typography.titleMedium)
                                } else {
                                    Text("START SAFE WALK", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }"""

content = content.replace(old_bottom_panel, new_bottom_panel)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
