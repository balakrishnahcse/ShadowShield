import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

pattern = r'Box\(modifier = Modifier\.fillMaxSize\(\)\.padding\(paddingValues\)\) \{'
replacement = """Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            val apiKey = com.example.BuildConfig.MAPS_API_KEY
            if (apiKey.isEmpty() || apiKey == "YOUR_API_KEY" || apiKey == "dummy_maps_api_key") {
                Box(
                    modifier = Modifier.fillMaxSize().background(DarkBackground).zIndex(100f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = "Map Error", tint = SosRed, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Google Maps API Key Missing",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "To view the map and calculate routes, you must add your MAPS_API_KEY to the Secrets panel in AI Studio.",
                            color = Color.Gray,
                            fontSize = 16.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
"""
content = re.sub(pattern, replacement, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
