import os

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# km/h conversion: m/s to km/h is speed * 3.6
old_speed = """                            val speedFloat = currentSpeed
                            val mph = speedFloat * 2.23694f
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(String.format("%.0f", mph), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("mph", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                            }"""
new_speed = """                            val speedFloat = currentSpeed
                            val kmh = speedFloat * 3.6f
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(String.format("%.0f", kmh), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("km/h", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                            }"""
content = content.replace(old_speed, new_speed)

# Also fix the initial distance placeholder if needed
content = content.replace('"(0.0 mi)"', '"(0.0 km)"')
content = content.replace('"-- mi"', '"-- km"')

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
