import re
import os

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add missing colors directly
colors = """
import androidx.compose.ui.graphics.Color
val DarkBackground = Color(0xFF131313)
val DarkSurface = Color(0xFF1c1b1b)
val GreenAccent = Color(0xFF44dfab)
val LightBlue = Color(0xFFadc7ff)
val SosRed = Color(0xFFffb4ab)
"""
content = content.replace('import androidx.compose.ui.graphics.Color', colors)
content = content.replace('import com.example.ui.theme.DarkBackground\n', '')
content = content.replace('import com.example.ui.theme.DarkSurface\n', '')
content = content.replace('import com.example.ui.theme.GreenAccent\n', '')
content = content.replace('import com.example.ui.theme.LightBlue\n', '')
content = content.replace('import com.example.ui.theme.SosRed\n', '')

# Icons.AutoMirrored.Filled.TurnRight is not available, use Icons.Default.TurnRight
content = content.replace('Icons.AutoMirrored.Filled.TurnRight', 'Icons.AutoMirrored.Filled.ArrowForward')

# Fix triggerSos to triggerManualSOS
content = content.replace('mainViewModel.triggerSos("Emergency Button Pressed")', 'mainViewModel.triggerManualSOS()')

# Fix startJourney() missing dest
content = content.replace('mainViewModel.startJourney()', 'mainViewModel.startJourney(destinationName)')

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
