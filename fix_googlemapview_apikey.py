import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

new_imports = """
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
"""

content = content.replace("import androidx.compose.foundation.shape.RoundedCornerShape", "import androidx.compose.foundation.shape.RoundedCornerShape" + new_imports)

check_code = """    val context = LocalContext.current
    
    val apiKey = remember {
        try {
            val ai = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            ai.metaData?.getString("com.google.android.geo.API_KEY")
        } catch (e: Exception) {
            null
        }
    }
    
    val hasValidApiKey = apiKey != null && apiKey.isNotBlank() && apiKey != "YOUR_API_KEY" && !apiKey.startsWith("\\${")
"""

content = content.replace("    val context = LocalContext.current", check_code)

map_code = """
    val mapStyle = remember { MapStyleOptions(DARK_MAP_STYLE) }
    
    if (!hasValidApiKey) {
        Box(modifier = modifier.fillMaxSize().background(Color(0xFF0F1B2B)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Text("⚠️ Google Maps API Key Missing", color = Color(0xFFFF5A5F), fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(
                    "The 3D map requires a valid Google Maps API Key to render tiles.\\n\\n1. Open the Secrets panel in AI Studio\\n2. Add a secret named MAPS_API_KEY\\n3. Set the value to your Google Maps API Key", 
                    color = Color(0xFFEAF0F6), 
                    fontSize = 14.sp, 
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
        return
    }

    GoogleMap(
"""

content = content.replace("    val mapStyle = remember { MapStyleOptions(DARK_MAP_STYLE) }\n\n    GoogleMap(", map_code)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
