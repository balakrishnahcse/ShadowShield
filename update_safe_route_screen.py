import re

code = """package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.Screen
import com.example.ui.components.BottomNavBar
import com.example.viewmodel.MainViewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*

val DarkBackground = Color(0xFF131313)
val DarkSurface = Color(0xFF1c1b1b)
val GreenAccent = Color(0xFF44dfab)
val LightBlue = Color(0xFFadc7ff)
val SosRed = Color(0xFFffb4ab)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeRouteScreen(navController: NavController, mainViewModel: MainViewModel) {
    val location by mainViewModel.currentLocation.collectAsState()
    val isJourneyActive by mainViewModel.isJourneyActive.collectAsState()
    val destination by mainViewModel.destination.collectAsState()
    val destinationLatLng by mainViewModel.destinationLatLng.collectAsState()
    val originName by mainViewModel.origin.collectAsState()
    val originLatLng by mainViewModel.originLatLng.collectAsState()
    val safetyLevel by mainViewModel.safetyLevel.collectAsState()
    val routeDistance by mainViewModel.routeDistance.collectAsState()
    val routeEta by mainViewModel.routeEta.collectAsState()
    val currentSpeed by mainViewModel.currentSpeed.collectAsState()
    val routePoints by mainViewModel.routePoints.collectAsState()
    val routeStepText by mainViewModel.routeStepText.collectAsState()
    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsState()
    
    val searchResults by mainViewModel.placesSearchResults.collectAsState()
    val originSearchResults by mainViewModel.originSearchResults.collectAsState()
    
    var activeSearchField by remember { mutableStateOf("none") }
    var originInput by remember { mutableStateOf("") }
    var destinationInput by remember { mutableStateOf("") }
    
    val focusManager = LocalFocusManager.current
    
    var hasLocationPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasLocationPermission) mainViewModel.startLocationUpdates()
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    LaunchedEffect(originName) { if (originName.isNotEmpty()) originInput = originName }
    LaunchedEffect(destination) { if (destination.isNotEmpty()) destinationInput = destination }
    
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(40.7128, -74.0060), 15f)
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
                properties = MapProperties(
                    isMyLocationEnabled = hasLocationPermission,
                    mapType = MapType.NORMAL,
                    isTrafficEnabled = true
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    compassEnabled = false,
                    myLocationButtonEnabled = false
                )
            ) {
                if (routePoints.isNotEmpty()) {
                    Polyline(points = routePoints, color = Color.Blue, width = 12f)
                }
            }
            
            // Search Fields overlay (Top)
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column {
                        // Origin Field
                        OutlinedTextField(
                            value = originInput,
                            onValueChange = { originInput = it; activeSearchField = "origin"; mainViewModel.searchOriginPlaces(it) },
                            placeholder = { Text("From (Start Location)", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.Adjust, contentDescription = null, tint = Color.Gray) },
                            trailingIcon = {
                                if (originInput.isNotEmpty()) {
                                    IconButton(onClick = { originInput = ""; mainViewModel.searchOriginPlaces("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                activeSearchField = "origin"; mainViewModel.searchOriginPlaces(originInput)
                            }),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 0.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedTextColor = Color.White,
                                focusedTextColor = Color.White
                            ),
                            singleLine = true
                        )
                        Divider(color = Color.DarkGray, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        if (activeSearchField == "origin" && originSearchResults.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).background(DarkSurface)) {
                                items(originSearchResults) { res ->
                                    Text(
                                        text = res.displayName,
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            focusManager.clearFocus()
                                            mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                        }.padding(16.dp)
                                    )
                                    Divider(color = Color.DarkGray)
                                }
                            }
                        }

                        // Destination Field
                        OutlinedTextField(
                            value = destinationInput,
                            onValueChange = { destinationInput = it; activeSearchField = "destination"; mainViewModel.searchPlaces(it) },
                            placeholder = { Text("To (Destination)", color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.Gray) },
                            trailingIcon = {
                                IconButton(onClick = { destinationInput = ""; mainViewModel.searchPlaces("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                activeSearchField = "destination"; mainViewModel.searchPlaces(destinationInput)
                            }),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedTextColor = Color.White,
                                focusedTextColor = Color.White
                            ),
                            singleLine = true
                        )
                        if (activeSearchField == "destination" && searchResults.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).background(DarkSurface)) {
                                items(searchResults) { res ->
                                    Text(
                                        text = res.displayName,
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            activeSearchField = "none"
                                            focusManager.clearFocus()
                                            mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                        }.padding(16.dp)
                                    )
                                    Divider(color = Color.DarkGray)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Panel
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkBackground)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Speed: ${String.format("%.1f", currentSpeed)} km/h",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = routeEta.ifEmpty { "-- min" },
                                color = Color.White,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = routeDistance.ifEmpty { "-- km" },
                                color = Color.Gray,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        
                        // Risk level chip
                        val (riskColor, riskText) = when {
                            currentSpeed > 80f -> Pair(SosRed, "High")
                            currentSpeed in 40f..80f -> Pair(Color(0xFFFFA500), "Medium")
                            else -> Pair(GreenAccent, "Low")
                        }
                        Row(
                            modifier = Modifier
                                .border(1.dp, riskColor, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = riskColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = riskText, color = riskColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Navigation Instruction
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DarkSurface, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.SubdirectoryArrowRight, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = routeStepText.ifEmpty { "Proceed to route" }, color = Color.White, fontSize = 16.sp)
                            if (routeStepSubtext.isNotEmpty()) {
                                Text(text = routeStepSubtext, color = Color.Gray, fontSize = 14.sp)
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Bottom Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = { mainViewModel.triggerManualSOS() },
                            modifier = Modifier
                                .weight(0.25f)
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SosRed),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("*", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        }
                        
                        Button(
                            onClick = { 
                                if (isJourneyActive) mainViewModel.endJourneyManual()
                                else mainViewModel.startJourney(destinationInput)
                            },
                            modifier = Modifier
                                .weight(0.75f)
                                .height(56.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Adjust, contentDescription = null, tint = if (isJourneyActive) SosRed else GreenAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isJourneyActive) "End Journey" else "Start Journey", color = Color.White, fontSize = 16.sp)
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

