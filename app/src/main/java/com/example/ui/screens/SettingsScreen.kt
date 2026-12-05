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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavController
import com.example.Screen
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    mainViewModel: MainViewModel? = null
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE) }

    var autoRetryEnabled by remember { mutableStateOf(prefs.getBoolean("pref_auto_retry_enabled", true)) }
    var maxRetries by remember { mutableStateOf(prefs.getInt("pref_max_retries", 3)) }
    var retryInterval by remember { mutableStateOf(prefs.getInt("pref_retry_interval", 30)) }

    var fallSensitivity by remember { mutableStateOf(prefs.getFloat("alert_pref_fall_sensitivity", 1.4f)) }
    var countdownSecs by remember { mutableStateOf(prefs.getInt("alert_pref_countdown_seconds", 15)) }
    var sirenEnabled by remember { mutableStateOf(prefs.getBoolean("alert_pref_siren_enabled", true)) }
    var vibrateEnabled by remember { mutableStateOf(prefs.getBoolean("alert_pref_vibrate_enabled", true)) }

    var emergencyBrakingEnabled by remember { mutableStateOf(prefs.getBoolean("pref_emergency_braking_enabled", false)) }
    var ebCountdownSecs by remember { mutableStateOf(prefs.getInt("pref_eb_countdown_seconds", 20)) }
    var ebDecelThreshold by remember { mutableStateOf(prefs.getFloat("pref_eb_decel_threshold_mps2", 4.5f)) }

    var stationarySafetyCheckEnabled by remember { mutableStateOf(prefs.getBoolean("pref_stationary_safety_check_enabled", false)) }
    var stationaryThresholdSecs by remember { mutableStateOf(prefs.getInt("pref_stationary_threshold_seconds", 120)) }
    var stationaryCountdownSecs by remember { mutableStateOf(prefs.getInt("pref_stationary_countdown_seconds", 20)) }

    var sosGestureEnabled by remember { mutableStateOf(prefs.getBoolean("pref_sos_gesture", true)) }
    var bioAuthEnabled by remember { mutableStateOf(prefs.getBoolean("pref_bio_auth", false)) }
    var safeRouteAlertsEnabled by remember { mutableStateOf(prefs.getBoolean("pref_safe_route_alerts", true)) }
    var activeInfoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showChangePinDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.Security, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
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
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Security Section
            SettingsSection(title = "Security") {
                SettingsItemSwitch(
                    icon = Icons.Default.Gesture,
                    title = "SOS Gesture",
                    subtitle = "Shake device to trigger SOS",
                    checked = sosGestureEnabled,
                    onCheckedChange = {
                        sosGestureEnabled = it
                        prefs.edit().putBoolean("pref_sos_gesture", it).apply()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemSwitch(
                    icon = Icons.Default.Fingerprint,
                    title = "Bio-authentication",
                    subtitle = "Require fingerprint for app access",
                    checked = bioAuthEnabled,
                    onCheckedChange = {
                        bioAuthEnabled = it
                        prefs.edit().putBoolean("pref_bio_auth", it).apply()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemNav(
                    Icons.Default.Password,
                    "Change PIN",
                    "Update your emergency override PIN",
                    onClick = { showChangePinDialog = true }
                )
            }

            // Notifications Section
            SettingsSection(title = "Notifications") {
                SettingsItemSwitch(
                    icon = Icons.Default.NotificationsActive,
                    title = "Safe Route Alerts",
                    subtitle = "Notify when deviating from safe routes",
                    checked = safeRouteAlertsEnabled,
                    onCheckedChange = {
                        safeRouteAlertsEnabled = it
                        prefs.edit().putBoolean("pref_safe_route_alerts", it).apply()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemNav(Icons.Default.Group, "Emergency Contacts", "Manage who receives alerts", onClick = { navController.navigate(Screen.EmergencyContacts.route) })
            }

            // Stationary Safety Check Section (Disabled by default)
            SettingsSection(title = "Stationary Safety Check") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !stationarySafetyCheckEnabled
                            stationarySafetyCheckEnabled = next
                            prefs.edit().putBoolean("pref_stationary_safety_check_enabled", next).apply()
                            mainViewModel?.setStationarySafetyCheckEnabled(next)
                        }
                        .padding(16.dp)
                        .testTag("settings_stationary_safety_switch"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Stationary Safety Check", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Disabled by default so normal stops never cause false alerts. When enabled, prompts you if GPS + sensors detect no movement for $stationaryThresholdSecs sec during an active Safe Walk.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = stationarySafetyCheckEnabled,
                        onCheckedChange = {
                            stationarySafetyCheckEnabled = it
                            prefs.edit().putBoolean("pref_stationary_safety_check_enabled", it).apply()
                            mainViewModel?.setStationarySafetyCheckEnabled(it)
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Stationary Duration Threshold", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = "$stationaryThresholdSecs sec",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = stationaryThresholdSecs.toFloat(),
                        onValueChange = {
                            stationaryThresholdSecs = it.roundToInt()
                            prefs.edit().putInt("pref_stationary_threshold_seconds", stationaryThresholdSecs).apply()
                            mainViewModel?.setStationaryThresholdSeconds(stationaryThresholdSecs)
                        },
                        valueRange = 60f..600f,
                        steps = 8
                    )
                    Text(
                        "Requires fresh GPS fixes (≤40m accuracy) and ≥4 consecutive stationary samples before prompting once per incident.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Emergency Braking Safety Alert Section
            SettingsSection(title = "Emergency Braking Safety Alert") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !emergencyBrakingEnabled
                            emergencyBrakingEnabled = next
                            prefs.edit().putBoolean("pref_emergency_braking_enabled", next).apply()
                            mainViewModel?.setEmergencyBrakingEnabled(next)
                        }
                        .padding(16.dp)
                        .testTag("settings_emergency_braking_switch"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Emergency Braking Safety Alert", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Monitors sudden deceleration when vehicle GPS speed is ≥ 60 km/h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = emergencyBrakingEnabled,
                        onCheckedChange = {
                            emergencyBrakingEnabled = it
                            prefs.edit().putBoolean("pref_emergency_braking_enabled", it).apply()
                            mainViewModel?.setEmergencyBrakingEnabled(it)
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Braking Alert Countdown", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = "$ebCountdownSecs sec",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = ebCountdownSecs.toFloat(),
                        onValueChange = {
                            ebCountdownSecs = it.roundToInt()
                            prefs.edit().putInt("pref_eb_countdown_seconds", ebCountdownSecs).apply()
                            mainViewModel?.setEmergencyBrakingCountdownSeconds(ebCountdownSecs)
                        },
                        valueRange = 10f..60f,
                        steps = 9
                    )
                    Text(
                        "Time to tap \"I'M SAFE\" before automatic SOS is initiated to saved emergency contacts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Deceleration Threshold", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = String.format("%.1f m/s²", ebDecelThreshold),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = ebDecelThreshold,
                        onValueChange = {
                            ebDecelThreshold = it
                            prefs.edit().putFloat("pref_eb_decel_threshold_mps2", it).apply()
                            mainViewModel?.setEmergencyBrakingDecelThreshold(it)
                        },
                        valueRange = 3.0f..10.0f,
                        steps = 13
                    )
                    Text(
                        "Safety Disclosure: Only evaluates when a valid, fresh GPS fix shows speed ≥ 60.0 km/h prior to braking. Phone GPS and accelerometer sensors cannot replace vehicle airbags/telematics and may be inaccurate in tunnels, indoor parking, or poor satellite reception.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Alert Preferences Section
            SettingsSection(title = "Alert Preferences") {
                // 1. G-Force Threshold Slider
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Fall G-Force Threshold", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = String.format("%.2f G", fallSensitivity),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = fallSensitivity,
                        onValueChange = { 
                            fallSensitivity = it
                            prefs.edit().putFloat("alert_pref_fall_sensitivity", it).apply()
                        },
                        valueRange = 1.0f..3.0f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    val sensDesc = when {
                        fallSensitivity < 1.3f -> "Highly Sensitive: May trigger during jumps or jogging."
                        fallSensitivity < 1.7f -> "Standard Sensitivity: Recommended for general daily safety."
                        fallSensitivity < 2.2f -> "Moderate Sensitivity: Triggers only on hard, direct falls."
                        else -> "Low Sensitivity: Triggers on heavy impacts only."
                    }
                    Text(sensDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                // 2. Countdown Timer Slider
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Emergency Countdown", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            text = "$countdownSecs sec",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = countdownSecs.toFloat(),
                        onValueChange = { 
                            countdownSecs = it.roundToInt()
                            prefs.edit().putInt("alert_pref_countdown_seconds", countdownSecs).apply()
                        },
                        valueRange = 5f..60f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    Text("Interval to cancel alert before emergency triggers.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                // 3. Siren Warning toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { 
                            sirenEnabled = !sirenEnabled
                            prefs.edit().putBoolean("alert_pref_siren_enabled", sirenEnabled).apply()
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Siren Warning Sound", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("Loud ringtone during countdown alert", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = sirenEnabled,
                        onCheckedChange = { 
                            sirenEnabled = it
                            prefs.edit().putBoolean("alert_pref_siren_enabled", it).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)

                // 4. Haptic Pulses toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { 
                            vibrateEnabled = !vibrateEnabled
                            prefs.edit().putBoolean("alert_pref_vibrate_enabled", vibrateEnabled).apply()
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Haptic Pulses", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("Vibrate during countdown alert", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = vibrateEnabled,
                        onCheckedChange = { 
                            vibrateEnabled = it
                            prefs.edit().putBoolean("alert_pref_vibrate_enabled", it).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }
            }

            // Emergency Call Retry Section
            SettingsSection(title = "Emergency Call Retry") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { 
                            autoRetryEnabled = !autoRetryEnabled
                            prefs.edit().putBoolean("pref_auto_retry_enabled", autoRetryEnabled).apply()
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.PhoneCallback, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Auto-Retry Calls", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("Retry calling contacts if unanswered", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = autoRetryEnabled,
                        onCheckedChange = { 
                            autoRetryEnabled = it
                            prefs.edit().putBoolean("pref_auto_retry_enabled", it).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }

                if (autoRetryEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(16.dp))
                                Text("Max Call Retries", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text("$maxRetries attempts", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = maxRetries.toFloat(),
                            onValueChange = { 
                                maxRetries = it.roundToInt()
                                prefs.edit().putInt("pref_max_retries", maxRetries).apply()
                            },
                            valueRange = 1f..5f,
                            steps = 3,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                        Text("Maximum call attempts per contact before moving to the next contact.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(16.dp))
                                Text("Retry Interval", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text("$retryInterval sec", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = retryInterval.toFloat(),
                            onValueChange = { 
                                retryInterval = it.roundToInt()
                                prefs.edit().putInt("pref_retry_interval", retryInterval).apply()
                            },
                            valueRange = 10f..120f,
                            steps = 10,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                        Text("Delay to wait before redialing or shifting to the next contact.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Data & Privacy Section
            SettingsSection(title = "Data & Privacy") {
                var retentionHours by remember { mutableStateOf(prefs.getInt("alert_pref_emergency_retention_hours", 24)) }
                
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Emergency Data Retention", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text("$retentionHours hrs", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = retentionHours.toFloat(),
                        onValueChange = { 
                            retentionHours = it.roundToInt()
                            prefs.edit().putInt("alert_pref_emergency_retention_hours", retentionHours).apply()
                        },
                        valueRange = 1f..72f,
                        steps = 70,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    Text("Hours to keep tracking data after an emergency is resolved.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemNav(
                    Icons.Default.MyLocation,
                    "Location Sharing",
                    "Only during active SOS or explicit consent",
                    onClick = {
                        activeInfoDialog = Pair(
                            "Location Sharing Policy",
                            "ShadowShield only shares your live GPS coordinates when an SOS alert is triggered or when you explicitly confirm 'Share Now' on the Dashboard."
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemNav(
                    Icons.Default.Policy,
                    "Privacy Policy",
                    "Read our data handling guidelines",
                    onClick = {
                        activeInfoDialog = Pair(
                            "Privacy & Data Protection",
                            "Your emergency contacts, journey records, and safety alerts are stored locally on your device using Android Room and synced only to your authenticated account when signed in. Location coordinates are never sold or shared with third-party advertisers."
                        )
                    }
                )
            }

            // General Section
            SettingsSection(title = "General") {
                SettingsItemNav(
                    Icons.Default.Language,
                    "Language",
                    "English (US)",
                    onClick = {
                        activeInfoDialog = Pair(
                            "Application Language",
                            "ShadowShield is currently configured for English (US). Voice navigation and emergency SMS templates use your system locale settings."
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                SettingsItemNav(
                    Icons.Default.Info,
                    "About",
                    "Version 2.4.1",
                    onClick = {
                        activeInfoDialog = Pair(
                            "About ShadowShield v2.4.1",
                            "ShadowShield is an AI-powered personal safety and emergency assistance application featuring real-world OpenStreetMap & Google Maps navigation, live GPS speed telemetry, fall detection, and automated SOS dispatch."
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { 
                            authViewModel.logout()
                            navController.navigate(Screen.Login.route) { popUpTo(0) } 
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Sign Out", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    activeInfoDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { activeInfoDialog = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body) },
            confirmButton = {
                Button(onClick = { activeInfoDialog = null }) {
                    Text("OK")
                }
            }
        )
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf(prefs.getString("pref_override_pin", "1234") ?: "1234") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Emergency Override PIN", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a 4-digit PIN used to verify safety overrides:")
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) newPin = it },
                        label = { Text("Override PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPin.length >= 4) {
                            prefs.edit().putString("pref_override_pin", newPin).apply()
                            showChangePinDialog = false
                            android.widget.Toast.makeText(context, "Emergency PIN updated.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
        ) {
            content()
        }
    }
}

@Composable
fun SettingsItemSwitch(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
fun SettingsItemNav(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
