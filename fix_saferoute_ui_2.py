import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# I want showMapOnly to not hide the search bar completely. 
# Or actually, the screenshot 1 has a search bar floating ON TOP of the dark grid.
# The user wants the map to always be the background, AND the search bar floating on top.
# So I should remove showMapOnly from the Screen 1 condition completely, or just ignore showMapOnly.

content = content.replace(
    "if (!showMapOnly && !isJourneyActive && destinationLatLng == null) {",
    "if (!isJourneyActive && destinationLatLng == null) {"
)

# And if they click "Map View" from the card?
# In Screenshot 1, there is a "Map View" button under the card.
# If we always show the map, they don't need a "Map View" button anymore. Let's remove the "Map View" button from the bottom of Screen 1.
map_view_button_regex = r'Spacer\(modifier = Modifier.weight\(1f\)\)\s*Column\(\s*modifier = Modifier.fillMaxWidth\(\)\.clickable \{ showMapOnly = true \}\.padding\(16\.dp\),\s*horizontalAlignment = Alignment\.CenterHorizontally\s*\)\s*\{\s*Icon\(Icons\.Default\.Map, contentDescription = "Map View", tint = Color\.Gray, modifier = Modifier\.size\(32\.dp\)\)\s*Spacer\(modifier = Modifier\.height\(8\.dp\)\)\s*Text\("Map View", color = Color\.Gray\)\s*\}'
content = re.sub(map_view_button_regex, '', content, flags=re.MULTILINE)

# And let's make the RecentItems clickable to trigger searchPlaces so they can test easily
content = content.replace(
    "RecentItem(Icons.Default.Home, \"Home\", \"123 Safe St, Cityville\")",
    "Box(modifier=Modifier.clickable{ mainViewModel.searchPlaces(\"Home\") }) { RecentItem(Icons.Default.Home, \"Home\", \"123 Safe St, Cityville\") }"
)
content = content.replace(
    "RecentItem(Icons.Default.Business, \"Office\", \"456 Corporate Blvd, Metropolis\")",
    "Box(modifier=Modifier.clickable{ mainViewModel.searchPlaces(\"Office\") }) { RecentItem(Icons.Default.Business, \"Office\", \"456 Corporate Blvd, Metropolis\") }"
)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
