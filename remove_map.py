import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Pattern to remove OsmMapView block
pattern = r'\s*// Map Background\s*OsmMapView\([^)]+\)'

content = re.sub(pattern, '\n            // Map removed as requested', content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

