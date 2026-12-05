import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

if "var recenterTrigger" not in content:
    content = content.replace(
        "var destinationInput by remember { mutableStateOf(\"\") }",
        "var recenterTrigger by remember { mutableIntStateOf(0) }\n    var destinationInput by remember { mutableStateOf(\"\") }"
    )

    content = content.replace("recenterTrigger = 0", "recenterTrigger = recenterTrigger")

    # Add FAB for recentering
    fab = """
            // Recenter FAB
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.CenterEnd) {
                FloatingActionButton(
                    onClick = { recenterTrigger++ },
                    containerColor = DarkSurface,
                    contentColor = LightBlue,
                    modifier = Modifier.padding(bottom = 120.dp).size(48.dp)
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Recenter")
                }
            }
"""
    # Insert it right before floating SOS
    content = content.replace(
        "            // Floating SOS (Only on Screen 1 or Map Selection)",
        fab + "\n            // Floating SOS (Only on Screen 1 or Map Selection)"
    )

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
