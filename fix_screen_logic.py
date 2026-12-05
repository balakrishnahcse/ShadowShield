import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Fix Screen 1 Condition
screen_1_old = r'if \(!isJourneyActive && destinationLatLng == null\) \{'
screen_1_new = r'if (!isJourneyActive && (destinationLatLng == null || originLatLng == null)) {'
content = re.sub(screen_1_old, screen_1_new, content)

# Fix Screen 2 Condition
screen_2_old = r'else if \(destinationLatLng != null && !isJourneyActive\) \{'
screen_2_new = r'else if (!isJourneyActive && destinationLatLng != null && originLatLng != null) {'
content = re.sub(screen_2_old, screen_2_new, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
