import re
import os

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# I need to move the val declarations out of imports
old_colors = """import androidx.compose.ui.graphics.Color
val DarkBackground = Color(0xFF131313)
val DarkSurface = Color(0xFF1c1b1b)
val GreenAccent = Color(0xFF44dfab)
val LightBlue = Color(0xFFadc7ff)
val SosRed = Color(0xFFffb4ab)"""
new_colors = "import androidx.compose.ui.graphics.Color"
content = content.replace(old_colors, new_colors)

# Add the colors below imports
colors_dec = """
val DarkBackground = Color(0xFF131313)
val DarkSurface = Color(0xFF1c1b1b)
val GreenAccent = Color(0xFF44dfab)
val LightBlue = Color(0xFFadc7ff)
val SosRed = Color(0xFFffb4ab)
"""
content = content.replace('@OptIn(ExperimentalMaterial3Api::class)', colors_dec + '\n@OptIn(ExperimentalMaterial3Api::class)')

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
