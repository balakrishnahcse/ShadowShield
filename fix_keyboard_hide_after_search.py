import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add focusManager.clearFocus() when search button is clicked for origin
origin_search_old = r'androidx\.compose\.material3\.IconButton\(onClick = \{ \s*activeSearchField = "origin"\s*mainViewModel\.searchOriginPlaces\(originInput\) \s*\}\)'
origin_search_new = """androidx.compose.material3.IconButton(onClick = { 
                                        activeSearchField = "origin"
                                        mainViewModel.searchOriginPlaces(originInput)
                                        focusManager.clearFocus()
                                    })"""
content = re.sub(origin_search_old, origin_search_new, content)

origin_action_old = r'keyboardActions = KeyboardActions\(onSearch = \{\s*activeSearchField = "origin"\s*mainViewModel\.searchOriginPlaces\(originInput\)\s*\}\)'
origin_action_new = """keyboardActions = KeyboardActions(onSearch = {
                                    activeSearchField = "origin"
                                    mainViewModel.searchOriginPlaces(originInput)
                                    focusManager.clearFocus()
                                })"""
content = re.sub(origin_action_old, origin_action_new, content)

# Add focusManager.clearFocus() when search button is clicked for destination
dest_search_old = r'androidx\.compose\.material3\.IconButton\(onClick = \{ \s*activeSearchField = "destination"\s*mainViewModel\.searchPlaces\(destinationInput\) \s*\}\)'
dest_search_new = """androidx.compose.material3.IconButton(onClick = { 
                                        activeSearchField = "destination"
                                        mainViewModel.searchPlaces(destinationInput)
                                        focusManager.clearFocus()
                                    })"""
content = re.sub(dest_search_old, dest_search_new, content)

dest_action_old = r'keyboardActions = KeyboardActions\(onSearch = \{\s*activeSearchField = "destination"\s*mainViewModel\.searchPlaces\(destinationInput\)\s*\}\)'
dest_action_new = """keyboardActions = KeyboardActions(onSearch = {
                                    activeSearchField = "destination"
                                    mainViewModel.searchPlaces(destinationInput)
                                    focusManager.clearFocus()
                                })"""
content = re.sub(dest_action_old, dest_action_new, content)


with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
