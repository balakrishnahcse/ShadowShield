import os, re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

zoom_logic = """                markerSource.setGeoJson(org.maplibre.geojson.FeatureCollection.fromFeatures(markerFeatures))
                
                if (routePoints.isNotEmpty() && !isJourneyActive) {
                    try {
                        val latLngBounds = org.maplibre.android.geometry.LatLngBounds.Builder()
                        routePoints.forEach { pt -> latLngBounds.include(pt) }
                        map.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(latLngBounds.build(), 100))
                    } catch (e: Exception) {}
                }
            }
        }
    }"""
content = content.replace('                markerSource.setGeoJson(org.maplibre.geojson.FeatureCollection.fromFeatures(markerFeatures))\n            }\n        }\n    }', zoom_logic)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

