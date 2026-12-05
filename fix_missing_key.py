import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add a warning if BuildConfig.MAPS_API_KEY == "dummy_maps_api_key"
warning_ui = """
            if (com.example.BuildConfig.MAPS_API_KEY == "dummy_maps_api_key") {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xCC000000)).padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.background(DarkSurface, RoundedCornerShape(16.dp)).padding(24.dp)) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = SosRed, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Google Maps API Key Missing", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("The map is blank because no API key is configured. Please add 'MAPS_API_KEY' to your Secrets panel.", color = Color.Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
"""

if "Google Maps API Key Missing" not in content:
    content = content.replace("            // Floating SOS", warning_ui + "\n            // Floating SOS")

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
