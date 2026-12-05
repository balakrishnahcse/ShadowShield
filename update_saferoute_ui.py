import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Replace Top Search Fields block
new_search_block = """            // Top Search Fields
            Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp).zIndex(10f)) {
                if (!isJourneyActive) {
                    if (routePoints.isNotEmpty()) {
                        // Compact Route Overview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Directions, contentDescription = null, tint = GreenAccent, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("From: $origin", color = Color.White, fontSize = 14.sp, maxLines = 1)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("To: $destination", color = Color.White, fontSize = 14.sp, maxLines = 1)
                                }
                                Icon(
                                    Icons.Default.Close, 
                                    contentDescription = "Clear Route", 
                                    tint = Color.Gray,
                                    modifier = Modifier.clickable {
                                        mainViewModel.clearRoute()
                                        originInput = ""
                                        destinationInput = ""
                                        activeSearchField = "none"
                                    }.padding(8.dp)
                                )
                            }
                        }
                    } else {
                        // Expanded Search Boxes
                        // From Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("From", color = Color.Gray, fontSize = 12.sp)
                                    BasicTextField(
                                        value = originInput,
                                        onValueChange = { originInput = it; activeSearchField = "origin"; mainViewModel.searchPlaces(it) },
                                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                                        cursorBrush = SolidColor(Color.White),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                    )
                                }
                                if (originInput.isNotEmpty()) {
                                    Icon(
                                        Icons.Default.Close, 
                                        contentDescription = "Clear", 
                                        tint = Color.Gray,
                                        modifier = Modifier.clickable { originInput = ""; mainViewModel.searchPlaces("") }.padding(8.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // To Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("To (Destination)", color = Color.Gray, fontSize = 12.sp)
                                    BasicTextField(
                                        value = destinationInput,
                                        onValueChange = { destinationInput = it; activeSearchField = "destination"; mainViewModel.searchPlaces(it) },
                                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                                        cursorBrush = SolidColor(Color.White),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                    )
                                }
                                if (destinationInput.isNotEmpty()) {
                                    Icon(
                                        Icons.Default.Close, 
                                        contentDescription = "Clear", 
                                        tint = Color.Gray,
                                        modifier = Modifier.clickable { destinationInput = ""; mainViewModel.searchPlaces("") }.padding(8.dp)
                                    )
                                }
                            }
                        }
                        
                        if (activeSearchField != "none" && searchResults.isNotEmpty()) {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(top = 4.dp).background(DarkSurface, RoundedCornerShape(12.dp))) {
                                items(searchResults) { res ->
                                    Text(
                                        text = res.displayName,
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            focusManager.clearFocus()
                                            if (activeSearchField == "origin") {
                                                mainViewModel.selectOriginPlace(res.displayName, res.lat, res.lon)
                                            } else if (activeSearchField == "destination") {
                                                mainViewModel.selectDestinationPlace(res.displayName, res.lat, res.lon)
                                            }
                                            activeSearchField = "none"
                                        }.padding(16.dp)
                                    )
                                    HorizontalDivider(color = Color.DarkGray)
                                }
                            }
                        }
                    }
                }
            }"""

content = re.sub(r'            // Top Search Fields\n            Column.*?\}\n                \}\n            \}', new_search_block, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

