import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

smartcast_old = """    // Off-route detection using PolyUtil
    val isOffRoute = remember(location, routePoints) {
        val loc = location
        if (loc == null || routePoints.isEmpty()) false
        else {
            val currentLatLng = com.google.android.gms.maps.model.LatLng(loc.latitude, loc.longitude)
            // 50 meters tolerance
            !com.google.maps.android.PolyUtil.isLocationOnPath(currentLatLng, routePoints, true, 50.0)
        }
    }"""

smartcast_new = """    // Off-route detection using PolyUtil
    val isOffRoute = remember(location, routePoints) {
        val currentLoc = location
        if (currentLoc == null || routePoints.isEmpty()) false
        else {
            val currentLatLng = com.google.android.gms.maps.model.LatLng(currentLoc.latitude, currentLoc.longitude)
            // 50 meters tolerance
            !com.google.maps.android.PolyUtil.isLocationOnPath(currentLatLng, routePoints, true, 50.0)
        }
    }"""

content = content.replace(smartcast_old, smartcast_new)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
