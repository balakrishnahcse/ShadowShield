import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

google_map_call = r'GoogleMapView\([\s\S]*?recenterTrigger = recenterTrigger\s*\)'

mock_map = """CanvasGridBackground()
            
            if (isJourneyActive) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width / 2, size.height - 200f)
                        lineTo(size.width / 2, size.height / 2)
                        lineTo(size.width / 4, size.height / 3)
                        lineTo(size.width / 4, 200f)
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF4285F4),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 12f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                    )
                    
                    // Current Position Node
                    drawCircle(
                        color = Color.White,
                        radius = 20f,
                        center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height - 200f)
                    )
                    drawCircle(
                        color = Color(0xFF4285F4),
                        radius = 14f,
                        center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height - 200f)
                    )
                }
            }"""

content = re.sub(google_map_call, mock_map, content)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
