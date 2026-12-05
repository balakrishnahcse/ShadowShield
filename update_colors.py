import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Update color constants at the top
color_target = """val DeepNavy = Color(0xFF131313)
val SoftTeal = Color(0xFF44dfab)
val TextMuted = Color(0xFF8b90a0)
val WarmAmber = Color(0xFFffb4ab)
val NavyPanel = Color(0xFF1c1b1b)"""

color_replacement = """val DeepNavy = Color(0xFF0F172A)
val SoftTeal = Color(0xFF10B981)
val TextMuted = Color(0xFF94A3B8)
val WarmAmber = Color(0xFFF59E0B)
val NavyPanel = Color(0xFF1E293B)"""

content = content.replace(color_target, color_replacement)

# Update hardcoded colors
content = content.replace('Color(0xFF161616)', 'Color(0xFF0F172A)')
content = content.replace('Color(0xFF1A1F2C)', 'Color(0xFF1E293B)')
content = content.replace('Color(0xFF6B8AFF)', 'Color(0xFF3B82F6)')
content = content.replace('Color(0xFF1E3A2F)', 'Color(0xFF064E3B)')
content = content.replace('Color(0xFF3A1E1E)', 'Color(0xFF7F1D1D)')
content = content.replace('Color(0xFFFF8A8A)', 'Color(0xFFEF4444)')
content = content.replace('Color(0xFF262626)', 'Color(0xFF1E293B)')
content = content.replace('Color(0xFFB00020)', 'Color(0xFFEF4444)')
content = content.replace('SolidColor(WarmAmber)', 'SolidColor(Color(0xFF3B82F6))')

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
