package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.Screen
import com.example.ui.components.BottomNavBar
import com.example.viewmodel.MainViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(navController: NavController, mainViewModel: MainViewModel) {
    val historyList by mainViewModel.history.collectAsState()
    val journeysList by mainViewModel.journeys.collectAsState()
    val brakingIncidentsList by mainViewModel.brakingIncidents.collectAsState()
    var selectedFilter by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("All") }
    var showFilterMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    val filteredHistory = androidx.compose.runtime.remember(historyList, selectedFilter) {
        when (selectedFilter) {
            "SOS" -> historyList.filter { it.type.contains("SOS", ignoreCase = true) }
            "Braking SOS" -> historyList.filter { it.type.contains("Braking", ignoreCase = true) }
            "Safe Walk" -> historyList.filter { it.type.contains("Safe Walk", ignoreCase = true) }
            else -> historyList
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ShadowShield", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                            .clip(CircleShape)
                            .clickable { navController.navigate(Screen.Profile.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = { BottomNavBar(navController, Screen.History.route) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Text("Safety History", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Your recent activity and protected\nroutes.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    Button(
                        onClick = { showFilterMenu = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Filter: $selectedFilter")
                    }
                    DropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = { showFilterMenu = false }
                    ) {
                        listOf("All", "SOS", "Braking SOS", "Safe Walk", "Journeys Only").forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedFilter = option
                                    showFilterMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val formatter = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())

            if (selectedFilter == "All" || selectedFilter == "Braking SOS" || selectedFilter == "SOS") {
                if (brakingIncidentsList.isNotEmpty()) {
                    Text(
                        "Emergency Braking Incidents (${brakingIncidentsList.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    brakingIncidentsList.forEachIndexed { index, incident ->
                        val isSosTriggered = incident.status.contains("SMS") || incident.status.contains("SOS") || incident.status == "NO_CONTACTS_CONFIGURED"
                        val coordInfo = if (incident.latitude != null && incident.longitude != null) {
                            val staleLabel = if (incident.isLocationStale) "Last known stale fix" else "Live GPS fix"
                            val accLabel = incident.locationAccuracyMeters?.let { "±${it.toInt()}m" } ?: ""
                            "$staleLabel (${"%.5f".format(incident.latitude)}, ${"%.5f".format(incident.longitude)} $accLabel)"
                        } else {
                            "GPS coordinates unavailable"
                        }
                        TimelineItem(
                            icon = Icons.Default.DirectionsCar,
                            iconTint = if (isSosTriggered) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            iconBg = if (isSosTriggered) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            title = "Emergency Braking (${"%.1f".format(incident.preBrakingSpeedKmh)} → ${"%.1f".format(incident.postBrakingSpeedKmh)} km/h)",
                            time = formatter.format(Date(incident.detectedAt)),
                            description = "Decel: ${"%.1f".format(incident.decelerationMps2)} m/s² • Drop: -${"%.1f".format(incident.speedDropKmh)} km/h\nLocation: $coordInfo\nOutcome: ${incident.dispatchSummary.ifBlank { incident.status }}",
                            titleColor = if (isSosTriggered) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            actionText = incident.status,
                            actionIcon = Icons.Default.Speed,
                            isLastInGroup = index == brakingIncidentsList.size - 1
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (selectedFilter == "All" || selectedFilter == "Journeys Only" || selectedFilter == "Safe Walk") {
                if (journeysList.isNotEmpty()) {
                    Text(
                        "Recorded Safe Walk Journeys (${journeysList.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    journeysList.forEachIndexed { index, journey ->
                        TimelineItem(
                            icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
                            title = "${journey.originName} → ${journey.destinationName}",
                            time = formatter.format(Date(journey.endTime)),
                            description = "Distance: ${"%.2f".format(journey.distanceKm)} km • Avg: ${"%.1f".format(journey.averageSpeedKmh)} km/h • Max: ${"%.1f".format(journey.maxSpeedKmh)} km/h",
                            actionText = "${journey.status} • ${journey.routeProvider}",
                            actionIcon = Icons.Default.Route,
                            isLastInGroup = index == journeysList.size - 1
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (selectedFilter != "Journeys Only") {
                Text(
                    "$selectedFilter Alerts",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                if (filteredHistory.isEmpty()) {
                    Text("No activity recorded for this filter yet.", modifier = Modifier.padding(16.dp))
                }

                filteredHistory.forEachIndexed { index, alert ->
                    TimelineItem(
                        icon = if (alert.type.contains("SOS")) Icons.Default.Warning else Icons.Default.Info,
                        iconTint = if (alert.type.contains("SOS")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        iconBg = if (alert.type.contains("SOS")) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                        title = alert.type,
                        time = formatter.format(Date(alert.timestamp)),
                        description = alert.description,
                        titleColor = if (alert.type.contains("SOS")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        isLastInGroup = index == filteredHistory.size - 1
                    )
                }
            } else if (journeysList.isEmpty()) {
                Text("No journeys recorded yet. Start a journey in Safe Walk to log route telemetry.", modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
fun TimelineItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    time: String,
    description: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    actionText: String? = null,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    bottomExtra: @Composable (() -> Unit)? = null,
    isLastInGroup: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Timeline line and icon
        Box(modifier = Modifier.width(64.dp)) {
            if (!isLastInGroup) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(2.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = 24.dp) // Start after icon
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(iconBg, CircleShape)
                    .border(1.dp, iconBg.copy(alpha = 1f), CircleShape) // slight border
                    .align(Alignment.TopCenter),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint)
            }
        }

        // Card Content
        Column(
            modifier = Modifier
                .weight(1f)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor, modifier = Modifier.weight(1f))
                Text(time, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
            
            if (actionText != null && actionIcon != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(actionIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(actionText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            
            if (bottomExtra != null) {
                Spacer(modifier = Modifier.height(12.dp))
                bottomExtra()
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}
