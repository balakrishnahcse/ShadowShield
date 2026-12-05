package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.sqrt
import com.example.service.FallDetectionService
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("trigger_sos", false)) {
            if (::mainViewModel.isInitialized) {
                mainViewModel.triggerFallDetected()
            }
            // Turn on screen and show over lock screen
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }
    }

    private lateinit var mainViewModel: MainViewModel

    private val fallReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == FallDetectionService.ACTION_FALL_DETECTED) {
                mainViewModel.triggerFallDetected()
            }
        }
    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
            val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
            val smsGranted = permissions[Manifest.permission.SEND_SMS] ?: false
            
            if (fineLocationGranted && coarseLocationGranted) {
                try {
                    mainViewModel.startFallDetectionService()
                    mainViewModel.startLocationUpdates()
                } catch(e: Exception) {
                    e.printStackTrace()
                }
            } else {
                Toast.makeText(this, "Location permission is required for full functionality.", Toast.LENGTH_LONG).show()
            }
            
            if (!smsGranted) {
                Toast.makeText(this, "SMS permission is required to notify emergency contacts.", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Allow the activity to show over lock screen and wake the screen up
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            try {
                val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
                keyguardManager.requestDismissKeyguard(this, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        enableEdgeToEdge()
        
        // Request mandatory permissions explicitly
        requestPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.SEND_SMS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.CAMERA,
                Manifest.permission.POST_NOTIFICATIONS
            )
        )

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    mainViewModel = viewModel()
                    val authViewModel: AuthViewModel = viewModel()
                    
                    DisposableEffect(Unit) {
                        val filter = IntentFilter(FallDetectionService.ACTION_FALL_DETECTED)
                        androidx.core.content.ContextCompat.registerReceiver(
                            this@MainActivity,
                            fallReceiver,
                            filter,
                            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
                        )
                        
                        val launchIntent = this@MainActivity.intent
                        if (launchIntent?.getBooleanExtra("trigger_sos", false) == true) {
                            mainViewModel.triggerFallDetected()
                            launchIntent.removeExtra("trigger_sos")
                        }
                        
                        if (androidx.core.content.ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            try {
                                mainViewModel.startFallDetectionService()
                    mainViewModel.startLocationUpdates()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                        
                        onDispose {
                            unregisterReceiver(fallReceiver)
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AppNavigator(mainViewModel, authViewModel)
                        
                        val showCountdown by mainViewModel.showCountdown.collectAsState()
                        val isSosActive by mainViewModel.isSosActive.collectAsState()
                        val countdownTime by mainViewModel.countdownTime.collectAsState()

                        if (showCountdown) {
                            androidx.compose.ui.window.Dialog(
                                onDismissRequest = { /* Cannot dismiss without clicking */ },
                                properties = androidx.compose.ui.window.DialogProperties(
                                    dismissOnBackPress = false,
                                    dismissOnClickOutside = false,
                                    usePlatformDefaultWidth = false
                                )
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(32.dp),
                                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        androidx.compose.material3.Icon(
                                            imageVector = androidx.compose.material.icons.Icons.Default.Warning,
                                            contentDescription = "Warning",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(120.dp)
                                        )
                                        Spacer(modifier = Modifier.height(24.dp))
                                        androidx.compose.material3.Text(
                                            text = "SOS ALERT TRIGGERED!",
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        androidx.compose.material3.Text(
                                            text = "Sending emergency broadcast to all contacts in:",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(32.dp))
                                        androidx.compose.material3.Text(
                                            text = "$countdownTime",
                                            style = MaterialTheme.typography.displayLarge.copy(
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                                                fontSize = 96.sp
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.height(48.dp))
                                        androidx.compose.material3.Button(
                                            onClick = { mainViewModel.cancelCountdown() },
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(80.dp),
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                                        ) {
                                            androidx.compose.material3.Text(
                                                "I AM SAFE / CANCEL ALERT",
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isSosActive) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { /* Cannot dismiss without clicking */ },
                                title = { androidx.compose.material3.Text("SOS ACTIVE", color = MaterialTheme.colorScheme.error, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                                text = {
                                    androidx.compose.material3.Text("Emergency alerts sent. Alarm and flashlight activated.")
                                },
                                confirmButton = {
                                    androidx.compose.material3.Button(
                                        onClick = { mainViewModel.cancelSOS() },
                                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        androidx.compose.material3.Text("DISABLE SOS")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavigator(mainViewModel: MainViewModel, authViewModel: AuthViewModel) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Screen.Splash.route) {
        composable(Screen.Splash.route) { SplashScreen(navController) }
        composable(Screen.Login.route) { LoginScreen(navController, authViewModel) }
        composable(Screen.Register.route) { RegisterScreen(navController, authViewModel) }
        composable(Screen.Dashboard.route) { DashboardScreen(navController, mainViewModel) }
        composable(Screen.SafeRoute.route) { SafeRouteScreen(navController, mainViewModel) }
        composable(Screen.Assistant.route) { AssistantScreen(navController) }
        composable(Screen.History.route) { HistoryScreen(navController, mainViewModel) }
        composable(Screen.EmergencyContacts.route) { EmergencyContactsScreen(navController, mainViewModel) }
        composable(Screen.Settings.route) { SettingsScreen(navController, authViewModel, mainViewModel) }
        composable(Screen.Profile.route) { ProfileScreen(navController, authViewModel, mainViewModel) }
        
    }
}
