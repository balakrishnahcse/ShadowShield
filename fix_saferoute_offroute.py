import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

offroute_old = """    // Off-route detection (simplified)
    val isOffRoute = remember(location, routePoints) {
        if (location == null || routePoints.isEmpty()) false
        else {
            // In a real app, calculate distance to nearest segment of polyline.
            // For now, we simulate safe state.
            false 
        }
    }"""

offroute_new = """    // Off-route detection using PolyUtil
    val isOffRoute = remember(location, routePoints) {
        if (location == null || routePoints.isEmpty()) false
        else {
            val currentLatLng = com.google.android.gms.maps.model.LatLng(location.latitude, location.longitude)
            // 50 meters tolerance
            !com.google.maps.android.PolyUtil.isLocationOnPath(currentLatLng, routePoints, true, 50.0)
        }
    }"""

content = content.replace(offroute_old, offroute_new)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
