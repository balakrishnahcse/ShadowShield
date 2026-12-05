import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Make sure LocalFocusManager is available
if "val focusManager =" not in content:
    content = content.replace("val searchResults by mainViewModel.placesSearchResults.collectAsState()", "val searchResults by mainViewModel.placesSearchResults.collectAsState()\n    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current")

# Add to origin clickable
content = content.replace("mainViewModel.selectOriginPlace(mainText, result.lat, result.lon)", "mainViewModel.selectOriginPlace(mainText, result.lat, result.lon)\n                                            focusManager.clearFocus()")

# Add to destination clickable
content = content.replace("mainViewModel.selectDestinationPlace(mainText, result.lat, result.lon)", "mainViewModel.selectDestinationPlace(mainText, result.lat, result.lon)\n                                            focusManager.clearFocus()")

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
