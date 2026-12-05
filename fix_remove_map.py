with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

target = """            // Map removed as requested,
                location = location,
                isJourneyActive = isJourneyActive,
                originLatLng = originLatLng ?: location?.let { com.google.android.gms.maps.model.LatLng(it.latitude, it.longitude) },
                destinationLatLng = destinationLatLng,
                routePoints = routePoints,
                destination = destinationName,
                recenterTrigger = 0
            )"""

content = content.replace(target, "            // Map removed as requested")

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
