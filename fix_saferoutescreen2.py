import re

content = """package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay

val DeepNavy = Color(0xFF131313)
val SoftTeal = Color(0xFF44dfab)
val TextMuted = Color(0xFF8b90a0)
val WarmAmber = Color(0xFFffb4ab)
val NavyPanel = Color(0xFF1c1b1b)

@Composable
fun SafeRouteScreen(
    navController: androidx.navigation.NavHostController,
    mainViewModel: MainViewModel
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    
    val location by mainViewModel.currentLocation.collectAsStateWithLifecycle()
    val isJourneyActive by mainViewModel.isJourneyActive.collectAsStateWithLifecycle()
    val destinationName by mainViewModel.destination.collectAsStateWithLifecycle()
    val originName by mainViewModel.origin.collectAsStateWithLifecycle()
    val destinationLatLng by mainViewModel.destinationLatLng.collectAsStateWithLifecycle()
    val originLatLng by mainViewModel.originLatLng.collectAsStateWithLifecycle()
    val routePoints by mainViewModel.routePoints.collectAsStateWithLifecycle()
    val routeEta by mainViewModel.routeEta.collectAsStateWithLifecycle()
    val routeDistance by mainViewModel.routeDistance.collectAsStateWithLifecycle()
    val routeStepText by mainViewModel.routeStepText.collectAsStateWithLifecycle()
    val routeStepSubtext by mainViewModel.routeStepSubtext.collectAsStateWithLifecycle()
    
    val originSearchResults by mainViewModel.originSearchResults.collectAsStateWithLifecycle()
    val placesSearchResults by mainViewModel.placesSearchResults.collectAsStateWithLifecycle()

    val hasLocationPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    var searchOriginQuery by remember { mutableStateOf("") }
    var searchDestQuery by remember { mutableStateOf("") }
    var showOriginResults by remember { mutableStateOf(false) }
    var showDestResults by remember { mutableStateOf(false) }
    
    LaunchedEffect(originName) {
        searchOriginQuery = originName
    }
    
    LaunchedEffect(destinationName) {
        searchDestQuery = destinationName
    }

    LaunchedEffect(searchOriginQuery) {
        if (searchOriginQuery.isNotEmpty() && searchOriginQuery != originName && searchOriginQuery.length >= 3) {
            delay(500)
            mainViewModel.searchOriginPlaces(searchOriginQuery)
            showOriginResults = true
        } else {
            showOriginResults = false
        }
    }

    LaunchedEffect(searchDestQuery) {
        if (searchDestQuery.isNotEmpty() && searchDestQuery != destinationName && searchDestQuery.length >= 3) {
            delay(500)
            mainViewModel.searchPlaces(searchDestQuery)
            showDestResults = true
        } else {
            showDestResults = false
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepNavy)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.ArrowBack, 
                        contentDescription = "Back", 
                        tint = Color.White,
                        modifier = Modifier.clickable { navController.popBackStack() }
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Safe Walk", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Protected", color = SoftTeal, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        containerColor = DeepNavy
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            
            // Map Background
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng ?: location?.let { com.google.android.gms.maps.model.LatLng(it.latitude, it.longitude) },
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destinationName,
                recenterTrigger = 0
            )

            // Top Search Cards
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp).zIndex(10f)) {
                
                // From Field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF161616), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text("From", color = TextMuted, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            BasicTextField(
                                value = searchOriginQuery,
                                onValueChange = { searchOriginQuery = it },
                                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                                cursorBrush = SolidColor(WarmAmber),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (searchOriginQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Close, 
                                    contentDescription = "Clear", 
                                    tint = TextMuted,
                                    modifier = Modifier.clickable { 
                                        searchOriginQuery = ""
                                        focusManager.clearFocus()
                                    }.padding(8.dp)
                                )
                            }
                        }
                    }
                }
                
                if (showOriginResults && originSearchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .background(Color(0xFF161616), RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                    ) {
                        items(originSearchResults) { res ->
                            Text(
                                text = res.displayName,
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                        showOriginResults = false
                                    }
                                    .padding(16.dp)
                            )
                            HorizontalDivider(color = Color.DarkGray)
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))

                // To Field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1A1F2C), RoundedCornerShape(12.dp)) // slightly bluish dark
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text("To (Destination)", color = TextMuted, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF6B8AFF), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            BasicTextField(
                                value = searchDestQuery,
                                onValueChange = { searchDestQuery = it },
                                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                                cursorBrush = SolidColor(Color(0xFF6B8AFF)),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (searchDestQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Close, 
                                    contentDescription = "Clear", 
                                    tint = TextMuted,
                                    modifier = Modifier.clickable { 
                                        searchDestQuery = ""
                                        mainViewModel.clearRoute()
                                        focusManager.clearFocus()
                                    }.padding(8.dp)
                                )
                            }
                        }
                    }
                }
                
                if (showDestResults && placesSearchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .background(Color(0xFF1A1F2C), RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                    ) {
                        items(placesSearchResults) { res ->
                            Text(
                                text = res.displayName,
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                        showDestResults = false
                                    }
                                    .padding(16.dp)
                            )
                            HorizontalDivider(color = Color.DarkGray)
                        }
                    }
                }
            }

            // Bottom Control Sheet
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xFF161616), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            val speedStr = location?.let { "%.1f".format(if (it.hasSpeed()) it.speed * 3.6f else 0f) } ?: "0.0"
                            Text("Speed: $speedStr km/h", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            
                            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = if (routeEta.isEmpty()) "-- min" else routeEta,
                                    color = Color(0xFF6B8AFF),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (routeDistance.isEmpty()) "(0.0 km)" else "($routeDistance)",
                                    color = TextMuted,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }
                        
                        // Status Chip
                        Box(
                            modifier = Modifier
                                .background(
                                    if (isJourneyActive) Color(0xFF1E3A2F) else Color(0xFF3A1E1E), 
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Shield, 
                                    contentDescription = null, 
                                    tint = if (isJourneyActive) SoftTeal else Color(0xFFFF8A8A), 
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (isJourneyActive) "High" else "Unknown (Ended manually)", 
                                    color = if (isJourneyActive) SoftTeal else Color(0xFFFF8A8A), 
                                    fontSize = 12.sp, 
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Info Panel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF262626), RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (isJourneyActive) Icons.Default.SubdirectoryArrowRight else Icons.Default.Navigation, 
                                contentDescription = null, 
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    if (isJourneyActive) routeStepText.ifEmpty { "Follow the path" } else "No journey in progress", 
                                    color = Color.White, 
                                    fontSize = 16.sp, 
                                    fontWeight = FontWeight.Bold
                                )
                                if (isJourneyActive) {
                                    Text(routeStepSubtext, color = TextMuted, fontSize = 14.sp)
                                } else {
                                    Text("Enter destination to start", color = TextMuted, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Buttons Row
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        // SOS Button
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color(0xFFB00020), RoundedCornerShape(12.dp))
                                .clickable { mainViewModel.triggerManualSOS() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AcUnit, contentDescription = "SOS", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        // Journey Button
                        Button(
                            onClick = { 
                                if (isJourneyActive) mainViewModel.endJourneyManual() 
                                else if (destinationLatLng != null) mainViewModel.startJourney(destinationName)
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isJourneyActive) Color(0xFF262626) else Color(0xFF6B8AFF),
                                contentColor = if (isJourneyActive) Color(0xFFFF8A8A) else DeepNavy
                            )
                        ) {
                            Icon(
                                if (isJourneyActive) Icons.Default.StopCircle else Icons.Default.PlayArrow, 
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (isJourneyActive) "End Journey" else "Start Journey", 
                                fontSize = 18.sp, 
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
"""

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
