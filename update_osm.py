import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

content = content.replace(
    'mapView.overlays.add(poiMarker)\n            }',
    'mapView.overlays.add(poiMarker)\n            }\n\n            val copyrightOverlay = org.osmdroid.views.overlay.CopyrightOverlay(ctx)\n            mapView.overlays.add(copyrightOverlay)'
)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
