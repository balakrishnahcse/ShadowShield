import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

target = 'val speedStr = location?.let { "%.1f".format(if (it.hasSpeed()) it.speed * 3.6f else 0f) } ?: "0.0"'
replacement = 'val speedStr = location?.let { if (it.hasSpeed()) "%.1f".format(it.speed * 3.6f) else "--" } ?: "--"'

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
