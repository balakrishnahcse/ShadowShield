import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

new_style = """const val DARK_MAP_STYLE = \"\"\"[
  { "elementType": "geometry", "stylers": [{"color": "#0b1326"}] },
  { "elementType": "labels.text.fill", "stylers": [{"color": "#8FA1B8"}] },
  { "elementType": "labels.text.stroke", "stylers": [{"color": "#0b1326"}] },
  { "featureType": "water", "elementType": "geometry", "stylers": [{"color": "#0C1929"}] },
  { "featureType": "poi.park", "elementType": "geometry", "stylers": [{"color": "#06281E"}] },
  { "featureType": "road.highway", "elementType": "geometry.fill", "stylers": [{"color": "#D97706"}] },
  { "featureType": "road.highway", "elementType": "geometry.stroke", "stylers": [{"color": "#92400E"}] },
  { "featureType": "road.arterial", "elementType": "geometry.fill", "stylers": [{"color": "#475569"}] },
  { "featureType": "road.arterial", "elementType": "geometry.stroke", "stylers": [{"color": "#334155"}] },
  { "featureType": "road.local", "elementType": "geometry.fill", "stylers": [{"color": "#1E293B"}] },
  { "featureType": "road.local", "elementType": "geometry.stroke", "stylers": [{"color": "#0F172A"}] }
]\"\"\""""

content = re.sub(r'const val DARK_MAP_STYLE = """.*?"""', new_style, content, flags=re.DOTALL)

# Update polyline
poly_target = """        if (routePoints.isNotEmpty()) {
            Polyline(
                points = routePoints,
                color = routeColor,
                width = 14f
            )
        }"""

poly_replacement = """        if (routePoints.isNotEmpty()) {
            // Outer casing
            Polyline(
                points = routePoints,
                color = Color(0xFF3B82F6),
                width = 24f,
                zIndex = 1f
            )
            // Inner core
            Polyline(
                points = routePoints,
                color = Color(0xFF93C5FD),
                width = 8f,
                zIndex = 2f
            )
        }"""

content = content.replace(poly_target, poly_replacement)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
