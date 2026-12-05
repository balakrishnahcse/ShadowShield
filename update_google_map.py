import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

# Add mapType parameter
content = content.replace("recenterTrigger: Int", "recenterTrigger: Int,\n    mapType: com.google.maps.android.compose.MapType = com.google.maps.android.compose.MapType.NORMAL")

# Update mapType usage
content = content.replace("mapType = com.google.maps.android.compose.MapType.NORMAL, isBuildingEnabled = true", "mapType = mapType, isBuildingEnabled = true")

# Ensure camera has a good 3D tilt when pointing at a single location
camera_logic_old = """            } else if (routePoints.isEmpty()) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(startPoint)
                            .zoom(16f)
                            .tilt(45f)
                            .build()
                    ),
                    durationMs = 1000
                )"""
camera_logic_new = """            } else if (routePoints.isEmpty()) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(startPoint)
                            .zoom(18f)
                            .tilt(60f)
                            .build()
                    ),
                    durationMs = 1000
                )"""
content = content.replace(camera_logic_old, camera_logic_new)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
