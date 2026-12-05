import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

content = content.replace('GoogleMapView', 'OsmMapView')
content = content.replace('com.google.android.gms.maps.model.LatLng', 'org.osmdroid.util.GeoPoint')

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
