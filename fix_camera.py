import re
with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

camera_logic_old = """    LaunchedEffect(location, originLatLng, destinationLatLng, isJourneyActive, recenterTrigger) {
        val startPoint = originLatLng ?: location?.let { LatLng(it.latitude, it.longitude) }
        if (startPoint != null) {
            if (isJourneyActive && location != null) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(location.latitude, location.longitude))
                            .zoom(18.5f)
                            .bearing(location.bearing)
                            .tilt(60f)
                            .build()
                    ),
                    durationMs = 1000
                )
            } else if (routePoints.isEmpty()) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(startPoint)
                            .zoom(18f)
                            .tilt(60f)
                            .build()
                    ),
                    durationMs = 1000
                )
            } else if (originLatLng != null && destinationLatLng != null && !isJourneyActive) {
                // Bounds
                try {
                    val bounds = com.google.android.gms.maps.model.LatLngBounds.Builder()
                        .include(originLatLng)
                        .include(destinationLatLng)
                        .build()
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newLatLngBounds(bounds, 150),
                        durationMs = 1000
                    )
                } catch(e: Exception) {
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newLatLngZoom(startPoint, 15f),
                        durationMs = 1000
                    )
                }
            } else if (recenterTrigger > 0) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(startPoint, 15f),
                    durationMs = 1000
                )
            }
        }
    }"""

camera_logic_new = """    LaunchedEffect(location, originLatLng, destinationLatLng, isJourneyActive, recenterTrigger) {
        if (isJourneyActive && location != null) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(location.latitude, location.longitude))
                        .zoom(18.5f)
                        .bearing(location.bearing)
                        .tilt(60f)
                        .build()
                ),
                durationMs = 1000
            )
        } else if (originLatLng != null && destinationLatLng != null && !isJourneyActive) {
            try {
                val bounds = com.google.android.gms.maps.model.LatLngBounds.Builder()
                    .include(originLatLng)
                    .include(destinationLatLng)
                    .build()
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngBounds(bounds, 150),
                    durationMs = 1000
                )
            } catch(e: Exception) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(originLatLng, 15f),
                    durationMs = 1000
                )
            }
        } else {
            val focusPoint = destinationLatLng ?: originLatLng ?: location?.let { LatLng(it.latitude, it.longitude) }
            if (focusPoint != null) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(focusPoint)
                            .zoom(16f)
                            .tilt(45f)
                            .build()
                    ),
                    durationMs = 1000
                )
            }
        }
    }"""

content = content.replace(camera_logic_old, camera_logic_new)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
