import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# Replace generic userAgent
content = content.replace(
    'Configuration.getInstance().userAgentValue = context.packageName',
    'Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"'
)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
