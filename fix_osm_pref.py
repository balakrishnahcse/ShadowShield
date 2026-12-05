import re
with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# Replace PreferenceManager usage entirely
content = content.replace("import android.preference.PreferenceManager", "import androidx.preference.PreferenceManager")

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
