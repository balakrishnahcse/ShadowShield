package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.example.Screen
import com.example.viewmodel.AuthViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Custom data class for beautiful vector-based avatars
data class AvatarTheme(
    val id: Int,
    val name: String,
    val startColor: Color,
    val endColor: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

val avatarThemes = listOf(
    AvatarTheme(0, "Navy Guardian", Color(0xFF1E3C72), Color(0xFF2A5298), Icons.Default.Security),
    AvatarTheme(1, "Amber Defender", Color(0xFFF5AF19), Color(0xFFE14D2A), Icons.Default.WorkspacePremium),
    AvatarTheme(2, "Crimson Lifesaver", Color(0xFFFF416C), Color(0xFFFF4B2B), Icons.Default.Favorite),
    AvatarTheme(3, "Emerald Protector", Color(0xFF11998E), Color(0xFF38EF7D), Icons.Default.Shield),
    AvatarTheme(4, "Indigo Shadow", Color(0xFF3F51B5), Color(0xFF00BCD4), Icons.Default.Visibility),
    AvatarTheme(5, "Sunset Explorer", Color(0xFFF12711), Color(0xFFF5AF19), Icons.Default.Explore)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    navController: NavController,
    authViewModel: AuthViewModel,
    mainViewModel: com.example.viewmodel.MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("shadowshield_prefs", Context.MODE_PRIVATE) }
    val contacts by mainViewModel.contacts.collectAsState()
    val journeys by mainViewModel.journeys.collectAsState()

    // Persistent State
    var userName by remember { mutableStateOf(prefs.getString("user_name", "Alex Mercer") ?: "Alex Mercer") }
    var avatarId by remember { mutableStateOf(prefs.getInt("avatar_id", 0)) }
    var currentPlan by remember { mutableStateOf(prefs.getString("subscription_plan", "Pro Guardian ($4.99/mo)") ?: "Pro Guardian ($4.99/mo)") }
    var isPremium by remember { mutableStateOf(prefs.getBoolean("is_premium", true)) }

    // Dialog control states
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSubscriptionDialog by remember { mutableStateOf(false) }
    var showEmergencyIdDialog by remember { mutableStateOf(false) }
    var showAlertPrefDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ShadowShield", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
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
                            .clip(CircleShape),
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Profile Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(100.dp)) {
                        val currentAvatar = avatarThemes.getOrElse(avatarId) { avatarThemes[0] }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(currentAvatar.startColor, currentAvatar.endColor)
                                    )
                                )
                                .border(4.dp, MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = currentAvatar.icon,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                .clickable { showEditProfileDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(userName, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier
                            .background(
                                if (isPremium) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) 
                                else MaterialTheme.colorScheme.surfaceVariant, 
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.dp, 
                                if (isPremium) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) 
                                else MaterialTheme.colorScheme.outline, 
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPremium) Icons.Default.Verified else Icons.Default.Info, 
                            contentDescription = null, 
                            tint = if (isPremium) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, 
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPremium) "Premium Member" else "Basic Free Plan", 
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), 
                            color = if (isPremium) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Stats Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard("${journeys.size}", "Safe Journeys", Icons.Default.Route, MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                StatCard("${contacts.size}", "Active Contacts", Icons.Default.Group, MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
            }

            // Real-world interactive features list
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
            ) {
                ProfileLink(Icons.Default.CardMembership, "Subscription Plan", badgeText = currentPlan) {
                    showSubscriptionDialog = true
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.1f))
                ProfileLink(Icons.Default.Badge, "Emergency ID Card", badgeText = "Configured") {
                    showEmergencyIdDialog = true
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.1f))
                ProfileLink(Icons.Default.NotificationsActive, "Alert Preferences", badgeText = "Advanced") {
                    showAlertPrefDialog = true
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.1f))
                ProfileLink(Icons.Default.Settings, "Settings", onClick = { navController.navigate(Screen.Settings.route) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.1f))
                ProfileLink(Icons.AutoMirrored.Filled.Logout, "Sign Out", color = MaterialTheme.colorScheme.error, onClick = { 
                    authViewModel.logout()
                    navController.navigate(Screen.Login.route) { popUpTo(0) } 
                })
            }
        }
    }

    // 1. DIALOG: EDIT PROFILE (NAME & AVATAR)
    if (showEditProfileDialog) {
        var tempName by remember { mutableStateOf(userName) }
        var tempAvatarId by remember { mutableStateOf(avatarId) }

        Dialog(onDismissRequest = { showEditProfileDialog = false }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Edit Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    
                    // Selected Avatar Preview
                    val selectedTheme = avatarThemes.getOrElse(tempAvatarId) { avatarThemes[0] }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(colors = listOf(selectedTheme.startColor, selectedTheme.endColor))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(selectedTheme.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }

                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Choose Avatar Style", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Start))
                    
                    // Horizontal Scroll of Premium Avatars
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        avatarThemes.forEach { theme ->
                            val isSelected = tempAvatarId == theme.id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors = listOf(theme.startColor, theme.endColor)))
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { tempAvatarId = theme.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(theme.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditProfileDialog = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                userName = tempName
                                avatarId = tempAvatarId
                                prefs.edit().apply {
                                    putString("user_name", tempName)
                                    putInt("avatar_id", tempAvatarId)
                                    apply()
                                }
                                showEditProfileDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }

    // 2. DIALOG: SUBSCRIPTION SELECTOR & PAYMENTS
    if (showSubscriptionDialog) {
        var purchaseInProgress by remember { mutableStateOf(false) }
        var purchaseSuccess by remember { mutableStateOf(false) }
        var selectedPlanName by remember { mutableStateOf(currentPlan) }

        Dialog(onDismissRequest = { if (!purchaseInProgress) showSubscriptionDialog = false }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (purchaseInProgress) {
                        Spacer(modifier = Modifier.height(20.dp))
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Processing Secure Transaction...", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text("Connecting with bank endpoint. Please wait.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(20.dp))
                    } else if (purchaseSuccess) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Subscription Activated!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("Your premium protection benefits are now live.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { showSubscriptionDialog = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("Done")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Subscription Plans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showSubscriptionDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Text("Unshackle your devices with continuous background scanning, adjustable sensitivities, and direct calling protocols.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        // Plan Option 1: Basic
                        PlanCard(
                            title = "Basic Free Plan",
                            price = "Free Forever",
                            description = "Standard fall checking, manual alerts",
                            isSelected = selectedPlanName.contains("Free"),
                            onClick = { selectedPlanName = "Basic Free Plan" }
                        )

                        // Plan Option 2: Pro
                        PlanCard(
                            title = "Pro Guardian",
                            price = "$4.99 / Month",
                            description = "Dynamic sensitivity slider, auto-calling, priority logs",
                            isSelected = selectedPlanName.contains("Pro Guardian"),
                            onClick = { selectedPlanName = "Pro Guardian ($4.99/mo)" }
                        )

                        // Plan Option 3: Ultimate
                        PlanCard(
                            title = "ShadowShield Ultimate",
                            price = "$49.99 / Year",
                            description = "Best Value. All Pro benefits, infinite contacts, maps logs",
                            isSelected = selectedPlanName.contains("Ultimate"),
                            onClick = { selectedPlanName = "Ultimate Yearly ($49.99/yr)" }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    purchaseInProgress = true
                                    delay(2000)
                                    purchaseInProgress = false
                                    purchaseSuccess = true
                                    
                                    currentPlan = selectedPlanName
                                    isPremium = !selectedPlanName.contains("Free")
                                    
                                    prefs.edit().apply {
                                        putString("subscription_plan", selectedPlanName)
                                        putBoolean("is_premium", !selectedPlanName.contains("Free"))
                                        apply()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Confirm & Process Security Payment")
                        }
                    }
                }
            }
        }
    }

    // 3. DIALOG: EMERGENCY ID CARD
    if (showEmergencyIdDialog) {
        var isEditingId by remember { mutableStateOf(false) }

        var bloodType by remember { mutableStateOf(prefs.getString("id_blood_type", "O-Positive (O+)") ?: "O-Positive (O+)") }
        var allergies by remember { mutableStateOf(prefs.getString("id_allergies", "Penicillin, Peanuts") ?: "Penicillin, Peanuts") }
        var medications by remember { mutableStateOf(prefs.getString("id_medications", "None") ?: "None") }
        var conditions by remember { mutableStateOf(prefs.getString("id_conditions", "Asthma") ?: "Asthma") }
        var emergencyContacts by remember { mutableStateOf(prefs.getString("id_emergency_contacts", "Primary: Dad, Secondary: Mom") ?: "Primary: Dad, Secondary: Mom") }

        Dialog(onDismissRequest = { showEmergencyIdDialog = false }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEditingId) "Edit ID Card" else "Emergency Medical ID", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showEmergencyIdDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    if (!isEditingId) {
                        // Digital ID Pass Style
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFB71C1C), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("FIRST RESPONDER CARD", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Box(
                                    modifier = Modifier.background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("SECURE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text("HOLDER NAME", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Text(userName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BLOOD TYPE", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                    Text(bloodType, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("CONDITIONS", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                    Text(conditions, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("ALLERGIES", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Text(allergies, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("MEDICATIONS", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Text(medications, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("EMERGENCY CONTACT REFERENCE", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                            Text(emergencyContacts, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = { isEditingId = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Edit Medical Credentials")
                        }
                    } else {
                        // Editing Medical ID Fields
                        OutlinedTextField(
                            value = bloodType,
                            onValueChange = { bloodType = it },
                            label = { Text("Blood Type") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = conditions,
                            onValueChange = { conditions = it },
                            label = { Text("Medical Conditions") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = allergies,
                            onValueChange = { allergies = it },
                            label = { Text("Allergies") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = medications,
                            onValueChange = { medications = it },
                            label = { Text("Medications") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = emergencyContacts,
                            onValueChange = { emergencyContacts = it },
                            label = { Text("Emergency Contact reference notes") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { isEditingId = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    prefs.edit().apply {
                                        putString("id_blood_type", bloodType)
                                        putString("id_allergies", allergies)
                                        putString("id_medications", medications)
                                        putString("id_conditions", conditions)
                                        putString("id_emergency_contacts", emergencyContacts)
                                        apply()
                                    }
                                    isEditingId = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save Card")
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. DIALOG: ALERT PREFERENCES (PHYSICAL SETTINGS SLIDERS)
    if (showAlertPrefDialog) {
        var sensValue by remember { mutableStateOf(prefs.getFloat("alert_pref_fall_sensitivity", 1.4f)) }
        var countdownSecs by remember { mutableStateOf(prefs.getInt("alert_pref_countdown_seconds", 15)) }
        var sirenEnabled by remember { mutableStateOf(prefs.getBoolean("alert_pref_siren_enabled", true)) }
        var vibrateEnabled by remember { mutableStateOf(prefs.getBoolean("alert_pref_vibrate_enabled", true)) }

        Dialog(onDismissRequest = { showAlertPrefDialog = false }) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Alert Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showAlertPrefDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Text(
                        "Configure physical parameters governing sensor sampling, thresholds, and warning mechanics.", 
                        style = MaterialTheme.typography.bodySmall, 
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. Sensitivity Slider
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Fall G-Force Threshold", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = String.format("%.2f G", sensValue), 
                                fontWeight = FontWeight.Bold, 
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        Slider(
                            value = sensValue,
                            onValueChange = { sensValue = it },
                            valueRange = 1.0f..3.0f,
                            steps = 19,
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                        )
                        
                        // Human readable text for sensitivity setting
                        val desc = when {
                            sensValue < 1.3f -> "Highly Sensitive: May trigger during jumps or jogging."
                            sensValue < 1.7f -> "Standard Sensitivity: Recommended for general daily safety."
                            sensValue < 2.2f -> "Moderate Sensitivity: Triggers only on hard, direct falls."
                            else -> "Low Sensitivity: Triggers on heavy impacts only."
                        }
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // 2. Countdown Timer Slider
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Emergency Countdown", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = "$countdownSecs Seconds", 
                                fontWeight = FontWeight.Bold, 
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        
                        Slider(
                            value = countdownSecs.toFloat(),
                            onValueChange = { countdownSecs = it.roundToInt() },
                            valueRange = 5f..60f,
                            steps = 11,
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.secondary)
                        )
                        Text("Interval before contacts receive secure SOS SMS links.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    // 3. Siren toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Siren Warning Sound", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Loud ringtone during countdown", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = sirenEnabled,
                            onCheckedChange = { sirenEnabled = it }
                        )
                    }

                    // 4. Vibration toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Haptic Pulses", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Vibrate during countdown alert", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = vibrateEnabled,
                            onCheckedChange = { vibrateEnabled = it }
                        )
                    }

                    Button(
                        onClick = {
                            prefs.edit().apply {
                                putFloat("alert_pref_fall_sensitivity", sensValue)
                                putInt("alert_pref_countdown_seconds", countdownSecs)
                                putBoolean("alert_pref_siren_enabled", sirenEnabled)
                                putBoolean("alert_pref_vibrate_enabled", vibrateEnabled)
                                apply()
                            }
                            showAlertPrefDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Save Preferences")
                    }
                }
            }
        }
    }
}

@Composable
fun PlanCard(
    title: String,
    price: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f) 
                             else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Text(price, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ProfileLink(
    icon: androidx.compose.ui.graphics.vector.ImageVector, 
    text: String, 
    badgeText: String? = null,
    color: Color = MaterialTheme.colorScheme.onBackground, 
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = if (color == MaterialTheme.colorScheme.error) color else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
        }
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            if (color != MaterialTheme.colorScheme.error) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun StatCard(value: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, iconTint: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier.background(iconTint.copy(alpha = 0.2f), RoundedCornerShape(12.dp)).padding(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
