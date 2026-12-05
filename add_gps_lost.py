import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

gps_lost_ui = """
            if (isJourneyActive && location == null) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xDD000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(Icons.Default.Satellite, contentDescription = "No Signal", tint = SosRed, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("GPS Signal Lost", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Waiting for location data. Please move to an open area.", color = Color.Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = { /* Force location refresh or just wait */ },
                            colors = ButtonDefaults.buttonColors(containerColor = LightBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                        ) {
                            Text("Retry Connection", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { mainViewModel.triggerManualSOS() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SosRed),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SosRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                        ) {
                            Text("Trigger Offline SOS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
"""

content = content.replace("            if (isDestinationReached) {", gps_lost_ui + "\n            if (isDestinationReached) {")

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
