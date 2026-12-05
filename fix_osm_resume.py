import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# Make sure it calls onResume during map creation or in AndroidView update block
# Right now we have:
#    AndroidView(
#        factory = { mapView },
#        modifier = modifier.fillMaxSize()
#    )

replacement = """
    // We must call onResume once when it is created, because if the lifecycle is already RESUMED,
    // the observer won't catch the transition.
    LaunchedEffect(Unit) {
        mapView.onResume()
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize()
    )"""

content = content.replace("""    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize()
    )""", replacement)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
