import os

code = """
package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.example.Screen
import com.example.ui.components.BottomNavBar
import com.example.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

val DarkBackground = Color(0xFF101014)
val DarkSurface = Color(0xFF232328)
val LightBlue = Color(0xFF6B9BFF)
val SosRed = Color(0xFFFF4D4D)
val GreenAccent = Color(0xFF28C76F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeRouteScreen(navController: NavController, mainViewModel: MainViewModel) {
    val location by mainViewModel.currentLocation.collectAsState()
    val isJourneyActive by mainViewModel.isJourneyActive.collectAsState()
    val destination by mainViewModel.destination.collectAsState()
    val destinationLatLng by mainViewModel.destinationLatLng.collectAsState()
    val safetyLevel by mainViewModel.safetyLevel.collectAsState()
    val showDeviationWarning by mainViewModel.showDeviationWarning.collectAsState()
    val routeDistance by mainViewModel.routeDistance.collectAsState()
    val routeEta by mainViewModel.routeEta.collectAsState()
    val currentSpeed by mainViewModel.currentSpeed.collectAsState()
    val routePoints by mainViewModel.routePoints.collectAsState()
    val travelMode by mainViewModel.travelMode.collectAsState()
    val distanceTravelled by mainViewModel.distanceTravelled.collectAsState()
    val journeyTimeSeconds by mainViewModel.journeyTimeSeconds.collectAsState()
    val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()

    val searchResults by mainViewModel.placesSearchResults.collectAsState()

    var showMapOnly by remember { mutableStateOf(false) }
    var activeSearchField by remember { mutableStateOf("none") }
    
    var destinationInput by remember { mutableStateOf("") }
    LaunchedEffect(destination) {
        if (destination.isNotEmpty()) destinationInput = destination
    }

    val etaMinutes = routeEta.filter { it.isDigit() }.toIntOrNull() ?: 0
    val arrivalTimeMs = System.currentTimeMillis() + etaMinutes * 60 * 1000L
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    val arrivalTimeString = formatter.format(Date(arrivalTimeMs))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ShadowShield", fontWeight = FontWeight.Bold, color = LightBlue)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    Icon(Icons.Default.Shield, contentDescription = "Security", tint = Color.LightGray, modifier = Modifier.padding(end = 16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        bottomBar = { BottomNavBar(navController, Screen.SafeRoute.route) },
        containerColor = DarkBackground
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            
            // Map Layer
            if (showMapOnly || isJourneyActive || destinationLatLng != null) {
                GoogleMapView(
                    modifier = Modifier.fillMaxSize(),
                    location = location,
                    isJourneyActive = isJourneyActive,
                    destinationLatLng = destinationLatLng,
                    routePoints = routePoints,
                    destination = destination,
                    recenterTrigger = 0
                )
            } else {
                // Initial Input Screen Grid Pattern
                CanvasGridBackground()
            }

            // Foreground UI
            Column(modifier = Modifier.fillMaxSize()) {
                if (!showMapOnly && !isJourneyActive && destinationLatLng == null) {
                    // SCREEN 1: Input Card
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Safe Route", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // Current Location
                            OutlinedTextField(
                                value = "My Current Location",
                                onValueChange = {},
                                readOnly = true,
                                leadingIcon = { Icon(Icons.Default.GpsFixed, contentDescription = null, tint = GreenAccent) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedBorderColor = Color.DarkGray,
                                    unfocusedTextColor = Color.LightGray
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            // Destination
                            OutlinedTextField(
                                value = destinationInput,
                                onValueChange = { 
                                    destinationInput = it
                                    activeSearchField = "destination"
                                    mainViewModel.searchPlaces(it)
                                },
                                placeholder = { Text("Where do you want to go?", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = SosRed) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedBorderColor = LightBlue,
                                    unfocusedTextColor = Color.White,
                                    focusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (activeSearchField == "destination" && searchResults.isNotEmpty()) {
                                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                                    items(searchResults) { result ->
                                        val mainText = result.displayName.split(",").firstOrNull() ?: ""
                                        Column(modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            mainViewModel.selectDestinationPlace(mainText, result.lat, result.lon)
                                            showMapOnly = true
                                        }.padding(12.dp)) {
                                            Text(mainText, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text(result.displayName, color = Color.Gray, fontSize = 12.sp)
                                        }
                                        HorizontalDivider(color = Color.DarkGray)
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            Text("RECENT", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            RecentItem(Icons.Default.Home, "Home", "123 Safe St, Cityville")
                            RecentItem(Icons.Default.Business, "Office", "456 Corporate Blvd, Metropolis")
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Column(
                        modifier = Modifier.fillMaxWidth().clickable { showMapOnly = true }.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Map, contentDescription = "Map View", tint = Color.Gray, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Map View", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
                else if (destinationLatLng != null && !isJourneyActive) {
                    // SCREEN 2: Map Selection
                    Spacer(modifier = Modifier.weight(1f))
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Drag handle
                            Box(modifier = Modifier.width(40.dp).height(4.dp).background(Color.DarkGray, CircleShape).align(Alignment.CenterHorizontally))
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            // Travel Modes
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TravelModeButton(Modifier.weight(1f), "Walking", Icons.Default.DirectionsWalk, travelMode == "foot") { mainViewModel.setTravelMode("foot") }
                                TravelModeButton(Modifier.weight(1f), "Driving", Icons.Default.DirectionsCar, travelMode == "car") { mainViewModel.setTravelMode("car") }
                                TravelModeButton(Modifier.weight(1f), "Two-wheeler", Icons.Default.DirectionsBike, travelMode == "bike") { mainViewModel.setTravelMode("bike") }
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(routeEta, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(" • ", color = Color.Gray)
                                    Text(routeDistance, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Arrival Time", color = Color.Gray, fontSize = 12.sp)
                                    Text(arrivalTimeString, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            Button(
                                onClick = { mainViewModel.startJourney(destination) },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LightBlue, contentColor = Color.Black)
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("START SAFE WALK", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                else if (isJourneyActive) {
                    // SCREEN 3: Active Journey
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        // LIVE badge
                        Row(
                            modifier = Modifier.background(Color(0xAA000000), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).background(GreenAccent, CircleShape))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("LIVE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        
                        // Speed badge
                        Column(
                            modifier = Modifier.size(64.dp).background(Color(0xAA000000), CircleShape),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val speedModeIcon = when(travelMode) { "car" -> Icons.Default.DirectionsCar "bike" -> Icons.Default.DirectionsBike else -> Icons.Default.DirectionsWalk }
                            Icon(speedModeIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("${String.format("%.0f", currentSpeed * 3.6f)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("km/h", color = Color.Gray, fontSize = 10.sp)
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("REMAINING", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(routeDistance, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("ETA", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(routeEta, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("ARRIVAL", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(arrivalTimeString, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("DIST. TRAVELLED", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(String.format("%.1f km", distanceTravelled), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            OutlinedButton(
                                onClick = { mainViewModel.endJourneyManual() },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SosRed),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.DarkGray)
                            ) {
                                Text("END JOURNEY", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Floating SOS (Only on Screen 1 or Map Selection)
            if (!isJourneyActive) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier.size(72.dp).background(SosRed, CircleShape).clickable { mainViewModel.triggerManualSOS() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("SOS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                }
            }

            // POPUPS
            if (showDeviationWarning) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.TopCenter) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp).padding(top = 40.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SosRed.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = SosRed)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Route Deviation Detected", color = SosRed, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("You have strayed from the secured path. Immediate recalculation advised.", color = Color.LightGray)
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { mainViewModel.respondToDeviationPrompt(true) }) {
                                    Text("Continue", color = Color.LightGray)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { mainViewModel.respondToDeviationPrompt(false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                                ) {
                                    Text("Recalculate Route", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            if (isDestinationReached) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(12.dp).background(GreenAccent, CircleShape))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("You Have Arrived", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                ArrivalTile(Modifier.weight(1f), "Distance", String.format("%.1f km", distanceTravelled), Icons.Default.Route)
                                ArrivalTile(Modifier.weight(1f), "Total Time", "${journeyTimeSeconds / 60} min", Icons.Default.Timer)
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                ArrivalTile(Modifier.weight(1f), "Arrival Time", arrivalTimeString, Icons.Default.Schedule)
                                ArrivalTile(Modifier.weight(1f), "Route Status", "Secure", Icons.Default.Shield, GreenAccent)
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { 
                                    mainViewModel.endJourneyManual()
                                    navController.navigate(Screen.Dashboard.route) { popUpTo(0) }
                                },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LightBlue, contentColor = Color.Black)
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Back to Dashboard", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasGridBackground() {
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val gridSize = 100f
        val cols = (size.width / gridSize).toInt()
        val rows = (size.height / gridSize).toInt()
        
        for (i in 0..cols) {
            drawLine(
                color = Color(0xFF1E1E24),
                start = androidx.compose.ui.geometry.Offset(i * gridSize, 0f),
                end = androidx.compose.ui.geometry.Offset(i * gridSize, size.height),
                strokeWidth = 2f
            )
        }
        for (i in 0..rows) {
            drawLine(
                color = Color(0xFF1E1E24),
                start = androidx.compose.ui.geometry.Offset(0f, i * gridSize),
                end = androidx.compose.ui.geometry.Offset(size.width, i * gridSize),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
fun RecentItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, address: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = LightBlue, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(title, color = Color.White, fontSize = 16.sp)
            Text(address, color = Color.Gray, fontSize = 14.sp)
        }
    }
}

@Composable
fun TravelModeButton(modifier: Modifier, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selected) LightBlue else Color(0xFF333333), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (selected) Color.Black else Color.LightGray, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, color = if (selected) Color.Black else Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ArrivalTile(modifier: Modifier, label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, valueColor: Color = Color.White) {
    Column(
        modifier = modifier.background(Color(0xFF1A1A1E), RoundedCornerShape(12.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(label, color = Color.Gray, fontSize = 12.sp)
        Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
"""

with open("app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt", "w") as f:
    f.write(code.strip())
