import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Remove the location permission request since it's a manual map now
perm_req = r'LaunchedEffect\(Unit\) \{\s*if \(!hasLocationPermission\) \{\s*permissionLauncher\.launch\(arrayOf\(\s*Manifest\.permission\.ACCESS_FINE_LOCATION,\s*Manifest\.permission\.ACCESS_COARSE_LOCATION\s*\)\)\s*\} else \{\s*mainViewModel\.startLocationUpdates\(\)\s*\}\s*\}'
content = re.sub(perm_req, '', content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
