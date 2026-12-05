import re
with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# Replace PreferenceManager
content = content.replace("import androidx.preference.PreferenceManager", "import android.preference.PreferenceManager")

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Remove mapType state
content = re.sub(r'    var mapType by remember \{ mutableStateOf\(com\.google\.maps\.android\.compose\.MapType\.NORMAL\) \}\n', '', content)

# Remove mapType parameter from OsmMapView call
content = content.replace("recenterTrigger = 0,\n                mapType = mapType", "recenterTrigger = 0")

# Remove mapType toggle button
toggle_btn = """            // Map Type Toggle Button
            androidx.compose.material3.FloatingActionButton(
                onClick = { 
                    mapType = if (mapType == com.google.maps.android.compose.MapType.NORMAL) {
                        com.google.maps.android.compose.MapType.HYBRID
                    } else {
                        com.google.maps.android.compose.MapType.NORMAL
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .offset(y = (-40).dp),
                containerColor = DarkSurface,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Layers, contentDescription = "Toggle Map Type")
            }"""
content = content.replace(toggle_btn, "")

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

