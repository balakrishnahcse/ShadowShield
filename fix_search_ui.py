import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Make sure we have the right imports
if "androidx.compose.foundation.text.KeyboardOptions" not in content:
    content = content.replace("import androidx.compose.ui.text.font.FontWeight", "import androidx.compose.ui.text.font.FontWeight\nimport androidx.compose.foundation.text.KeyboardOptions\nimport androidx.compose.foundation.text.KeyboardActions\nimport androidx.compose.ui.text.input.ImeAction")

# Fix Origin TextField
origin_old = r'OutlinedTextField\(\s*value = originInput,\s*onValueChange = \{\s*originInput = it\s*activeSearchField = "origin"\s*mainViewModel\.searchOriginPlaces\(it\)\s*\},[\s\S]*?shape = RoundedCornerShape\(12\.dp\)\s*\)'

origin_new = """OutlinedTextField(
                                value = originInput,
                                onValueChange = { 
                                    originInput = it
                                },
                                placeholder = { Text("Where from?", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.GpsFixed, contentDescription = null, tint = GreenAccent) },
                                trailingIcon = { 
                                    androidx.compose.material3.IconButton(onClick = { 
                                        activeSearchField = "origin"
                                        mainViewModel.searchOriginPlaces(originInput) 
                                    }) {
                                        Icon(Icons.Default.Search, contentDescription = "Search Origin", tint = LightBlue)
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    activeSearchField = "origin"
                                    mainViewModel.searchOriginPlaces(originInput)
                                }),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedBorderColor = LightBlue,
                                    unfocusedTextColor = Color.White,
                                    focusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )"""

content = re.sub(origin_old, origin_new, content)

# Fix Destination TextField
dest_old = r'OutlinedTextField\(\s*value = destinationInput,\s*onValueChange = \{\s*destinationInput = it\s*activeSearchField = "destination"\s*mainViewModel\.searchPlaces\(it\)\s*\},[\s\S]*?shape = RoundedCornerShape\(12\.dp\)\s*\)'

dest_new = """OutlinedTextField(
                                value = destinationInput,
                                onValueChange = { 
                                    destinationInput = it
                                },
                                placeholder = { Text("Where do you want to go?", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = SosRed) },
                                trailingIcon = { 
                                    androidx.compose.material3.IconButton(onClick = { 
                                        activeSearchField = "destination"
                                        mainViewModel.searchPlaces(destinationInput) 
                                    }) {
                                        Icon(Icons.Default.Search, contentDescription = "Search Destination", tint = LightBlue)
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    activeSearchField = "destination"
                                    mainViewModel.searchPlaces(destinationInput)
                                }),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedBorderColor = LightBlue,
                                    unfocusedTextColor = Color.White,
                                    focusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )"""

content = re.sub(dest_old, dest_new, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
