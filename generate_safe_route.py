import os

code = """package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.ui.components.BottomNavBar
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.GreenAccent
import com.example.ui.theme.LightBlue
import com.example.ui.theme.SosRed
import com.example.viewmodel.MainViewModel
import com.example.Screen
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeRouteScreen(navController: NavController, mainViewModel: MainViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    
    val location by mainViewModel.currentLocation.collectAsState()
    val isJourneyActive by mainViewModel.isJourneyActive.collectAsState()
    val destinationLatLng by mainViewModel.destinationLatLng.collectAsState()
    val originLatLng by mainViewModel.originLatLng.collectAsState()
    val routePoints by mainViewModel.routePoints.collectAsState()
    
    val searchResults by mainViewModel.placesSearchResults.collectAsState()
    val originSearchResults by mainViewModel.originSearchResults.collectAsState()
    
    val originName by mainViewModel.origin.collectAsState()
    val destinationName by mainViewModel.destination.collectAsState()
    
    val routeDistance by mainViewModel.routeDistance.collectAsState()
    val routeEta by mainViewModel.routeEta.collectAsState()
    val routeStepText by mainViewModel.routeStepText.collectAsState()
    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsState()
    
    val currentSpeed by mainViewModel.currentSpeed.collectAsState()
    val safetyLevel by mainViewModel.safetyLevel.collectAsState()
    
    var originInput by remember { mutableStateOf("") }
    var destinationInput by remember { mutableStateOf("") }
    var activeSearchField by remember { mutableStateOf("none") }
    
    var hasLocationPermission by remember { 
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, 
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasLocationPermission) {
            mainViewModel.startLocationUpdates()
        }
    }
    
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        } else {
            mainViewModel.startLocationUpdates()
        }
    }
    
    LaunchedEffect(originName) { if (originName.isNotEmpty()) originInput = originName }
    LaunchedEffect(destinationName) { if (destinationName.isNotEmpty()) destinationInput = destinationName }
    
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(20.5937, 78.9629), 5f) // Default India
    }
    
    LaunchedEffect(routePoints, originLatLng, destinationLatLng, location) {
        if (routePoints.isNotEmpty()) {
            val builder = LatLngBounds.Builder()
            routePoints.forEach { builder.include(it) }
            try {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(builder.build(), 100))
            } catch (e: Exception) { }
        } else if (originLatLng != null) {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(originLatLng!!, 15f))
        } else if (location != null) {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(location!!.latitude, location!!.longitude), 15f))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Safe Walk", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = "Protected", tint = GreenAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Protected", color = GreenAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        bottomBar = { BottomNavBar(navController, Screen.SafeRoute.route) },
        containerColor = DarkBackground
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            // Google Map Background
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(isMyLocationEnabled = hasLocationPermission, mapType = MapType.NORMAL),
                uiSettings = MapUiSettings(zoomControlsEnabled = false, compassEnabled = false)
            ) {
                if (routePoints.isNotEmpty()) {
                    Polyline(points = routePoints, color = Color.Blue, width = 12f)
                }
                if (originLatLng != null) {
                    Marker(
                        state = MarkerState(position = originLatLng!!),
                        title = "Start",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
                    )
                }
                if (destinationLatLng != null) {
                    Marker(
                        state = MarkerState(position = destinationLatLng!!),
                        title = "Destination",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                    )
                }
            }
            
            // Floating Top Cards for Search
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column {
                        // Origin Field
                        TextField(
                            value = originInput,
                            onValueChange = { originInput = it; activeSearchField = "origin"; mainViewModel.searchOriginPlaces(it) },
                            placeholder = { Text("From", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.GpsFixed, contentDescription = null, tint = Color.Gray) },
                            trailingIcon = {
                                if (originInput.isNotEmpty()) {
                                    IconButton(onClick = { originInput = ""; mainViewModel.searchOriginPlaces("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                                    }
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                        HorizontalDivider(color = Color.DarkGray, modifier = Modifier.padding(horizontal = 16.dp))
                        // Destination Field
                        TextField(
                            value = destinationInput,
                            onValueChange = { destinationInput = it; activeSearchField = "destination"; mainViewModel.searchPlaces(it) },
                            placeholder = { Text("To (Destination)", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.White) },
                            trailingIcon = {
                                if (destinationInput.isNotEmpty()) {
                                    IconButton(onClick = { destinationInput = ""; mainViewModel.searchPlaces("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                                    }
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                
                // Search Results Dropdown
                if (activeSearchField == "origin" && originSearchResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = DarkSurface)) {
                        LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                            items(originSearchResults) { result ->
                                Column(modifier = Modifier.fillMaxWidth().clickable {
                                    activeSearchField = "none"
                                    focusManager.clearFocus()
                                    mainViewModel.selectOriginPlace(result.displayName, result.lat, result.lon)
                                }.padding(12.dp)) {
                                    Text(result.displayName.split(",")[0], color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(result.displayName, color = Color.Gray, fontSize = 12.sp)
                                }
                                HorizontalDivider(color = Color.DarkGray)
                            }
                        }
                    }
                }
                
                if (activeSearchField == "destination" && searchResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = DarkSurface)) {
                        LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                            items(searchResults) { result ->
                                Column(modifier = Modifier.fillMaxWidth().clickable {
                                    activeSearchField = "none"
                                    focusManager.clearFocus()
                                    mainViewModel.selectDestinationPlace(result.displayName, result.lat, result.lon)
                                }.padding(12.dp)) {
                                    Text(result.displayName.split(",")[0], color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(result.displayName, color = Color.Gray, fontSize = 12.sp)
                                }
                                HorizontalDivider(color = Color.DarkGray)
                            }
                        }
                    }
                }
            }
            
            // Floating Bottom Journey Card
            if (originLatLng != null && destinationLatLng != null) {
                Card(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Top Row: Speed
                        Text(
                            text = "Speed: ${String.format("%.1f", currentSpeed)} km/h",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Second Row: Duration, Distance, Risk Chip
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(routeEta, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(routeDistance, color = Color.LightGray, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                            }
                            
                            val chipBgColor = when(safetyLevel) {
                                "High" -> SosRed.copy(alpha = 0.2f)
                                "Low" -> GreenAccent.copy(alpha = 0.2f)
                                else -> Color(0xFFFFA500).copy(alpha = 0.2f)
                            }
                            val chipTextColor = when(safetyLevel) {
                                "High" -> SosRed
                                "Low" -> GreenAccent
                                else -> Color(0xFFFFA500)
                            }
                            
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(chipBgColor)
                                    .border(1.dp, chipTextColor, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(safetyLevel, color = chipTextColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Third Row: Navigation Instruction
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.TurnRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(if (routeStepText.isEmpty()) "depart right on path" else routeStepText, color = Color.White, fontSize = 14.sp)
                                Text(if (routeStepSubtext.isEmpty()) "0.2 km" else routeStepSubtext, color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // Fourth Row: Emergency & End Journey
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Emergency Button
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(SosRed, RoundedCornerShape(12.dp))
                                    .clickable { mainViewModel.triggerSos("Emergency Button Pressed") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Star, contentDescription = "Emergency", tint = Color.White)
                            }
                            
                            // End Journey Button
                            Button(
                                onClick = {
                                    if (isJourneyActive) {
                                        mainViewModel.endJourneyManual()
                                    } else {
                                        mainViewModel.startJourney()
                                    }
                                },
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                            ) {
                                Box(modifier = Modifier.size(12.dp).background(if(isJourneyActive) SosRed else GreenAccent, CircleShape))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isJourneyActive) "End Journey" else "Start Journey", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
"""

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(code)
