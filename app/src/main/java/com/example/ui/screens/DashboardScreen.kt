package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.example.Screen
import com.example.ui.components.BottomNavBar
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(navController: NavController, mainViewModel: MainViewModel) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        mainViewModel.startLocationUpdates()
    }
    val showCountdown by mainViewModel.showCountdown.collectAsState()
    val countdownTime by mainViewModel.countdownTime.collectAsState()
    val isSosActive by mainViewModel.isSosActive.collectAsState()
    val isSirenActive by mainViewModel.isSirenActive.collectAsState()
    val currentLocation by mainViewModel.currentLocation.collectAsState()
    var showShareLocationConsent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showFakeCallOverlay by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var isFakeCallAnswered by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current


    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ShadowShield", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f), CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Protected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                            .clickable { navController.navigate(Screen.Profile.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Profile")
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = { BottomNavBar(navController, Screen.Dashboard.route) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                // System Active Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
                        .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("System Active", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Your location is secure and emergency contacts are standing by. Shield is monitoring your environment.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Actions Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ActionCard(
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        label = "Safe Walk",
                        onClick = { navController.navigate(Screen.SafeRoute.route) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionCard(
                        icon = Icons.Default.ShareLocation,
                        label = "Share Location",
                        onClick = {
                            showShareLocationConsent = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ActionCard(
                        icon = Icons.Default.Contacts,
                        label = "Contacts",
                        onClick = { navController.navigate(Screen.EmergencyContacts.route) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionCard(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = if (isSirenActive) "Stop Siren" else "Siren",
                        iconTint = MaterialTheme.colorScheme.error,
                        iconBg = if (isSirenActive) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                        onClick = { mainViewModel.toggleSiren() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ActionCard(
                        icon = Icons.Default.FlashlightOn,
                        label = "Flashlight",
                        onClick = { mainViewModel.toggleFlashlight() },
                        modifier = Modifier.weight(1f)
                    )
                    ActionCard(
                        icon = Icons.Default.PhoneCallback,
                        label = "Fake Call",
                        onClick = {
                            isFakeCallAnswered = false
                            showFakeCallOverlay = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // SOS Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .background(Color(0xFFFF4D4D).copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .background(Color(0xFFFF4D4D).copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = { mainViewModel.triggerManualSOS() },
                            modifier = Modifier.size(80.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4D4D), contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(4.dp, MaterialTheme.colorScheme.background),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("SOS", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp))
                        }
                    }
                }
            }

            if (showShareLocationConsent) {
                val locSummary = currentLocation?.let {
                    "Current GPS: ${"%.5f".format(it.latitude)}, ${"%.5f".format(it.longitude)}"
                } ?: "Acquiring live GPS coordinates..."
                AlertDialog(
                    onDismissRequest = { showShareLocationConsent = false },
                    title = { Text("Share Live Location?", fontWeight = FontWeight.Bold) },
                    text = {
                        Text("Do you consent to sending your current GPS location ($locSummary) via SMS to your saved emergency contacts and updating your live location?")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showShareLocationConsent = false
                                mainViewModel.shareLocationWithContacts("User Shared Location")
                            }
                        ) {
                            Text("Share Now")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showShareLocationConsent = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (showFakeCallOverlay) {
                var callSeconds by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                androidx.compose.runtime.DisposableEffect(showFakeCallOverlay, isFakeCallAnswered) {
                    val ringtoneUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
                    val ringtone = try {
                        if (!isFakeCallAnswered) android.media.RingtoneManager.getRingtone(context, ringtoneUri) else null
                    } catch (e: Exception) {
                        null
                    }
                    try {
                        ringtone?.play()
                    } catch (_: Exception) {}
                    onDispose {
                        try {
                            ringtone?.stop()
                        } catch (_: Exception) {}
                    }
                }
                androidx.compose.runtime.LaunchedEffect(isFakeCallAnswered) {
                    if (isFakeCallAnswered) {
                        callSeconds = 0
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            callSeconds++
                        }
                    }
                }
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showFakeCallOverlay = false },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF0F172A)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 48.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .background(Color(0xFF1E293B), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(52.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Mom (Safety Check)",
                                    color = Color.White,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isFakeCallAnswered) {
                                        "%02d:%02d".format(callSeconds / 60, callSeconds % 60)
                                    } else {
                                        "Incoming Mobile Call..."
                                    },
                                    color = Color(0xFF94A3B8),
                                    fontSize = 16.sp
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 48.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    FloatingActionButton(
                                        onClick = { showFakeCallOverlay = false },
                                        containerColor = Color(0xFFEF4444),
                                        contentColor = Color.White,
                                        shape = CircleShape,
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Icon(Icons.Default.CallEnd, contentDescription = "End Call", modifier = Modifier.size(32.dp))
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(if (isFakeCallAnswered) "End Call" else "Decline", color = Color.White)
                                }

                                if (!isFakeCallAnswered) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FloatingActionButton(
                                            onClick = { isFakeCallAnswered = true },
                                            containerColor = Color(0xFF10B981),
                                            contentColor = Color.White,
                                            shape = CircleShape,
                                            modifier = Modifier.size(72.dp)
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = "Answer Call", modifier = Modifier.size(32.dp))
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("Answer", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActionCard(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, iconTint: Color = MaterialTheme.colorScheme.primaryContainer, iconBg: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)) {
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(iconBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconTint)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
