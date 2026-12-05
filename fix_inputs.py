import re
with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Make sure inputs are strictly updated in the clickable block to avoid race conditions with LaunchedEffect
clickable_old = """                                            if (activeSearchField == "origin") {
                                                mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                            } else if (activeSearchField == "destination") {
                                                mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                            }
                                            activeSearchField = "none\""""

clickable_new = """                                            if (activeSearchField == "origin") {
                                                mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                                originInput = res.displayName
                                            } else if (activeSearchField == "destination") {
                                                mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                                destinationInput = res.displayName
                                            }
                                            activeSearchField = "none\""""

content = content.replace(clickable_old, clickable_new)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
