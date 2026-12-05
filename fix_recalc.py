import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

target = """                            if (!isLocationOnPath) {
                                isRouteDeviationWarning.value = true
                            } else {
                                isRouteDeviationWarning.value = false
                            }"""
replacement = """                            if (!isLocationOnPath) {
                                isRouteDeviationWarning.value = true
                                _originGeoPoint.value = GeoPoint(location.latitude, location.longitude)
                                updateRoute()
                            } else {
                                isRouteDeviationWarning.value = false
                            }"""
content = content.replace(target, replacement)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
