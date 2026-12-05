import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add imports
imports = """
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.Marker
import androidx.compose.ui.viewinterop.AndroidView
import android.preference.PreferenceManager
"""

if "org.osmdroid" not in content:
    content = content.replace("import androidx.compose.foundation.layout.*", imports + "\nimport androidx.compose.foundation.layout.*")

# Find the map area and replace it
# The area is currently:
# CanvasGridBackground()
# if (isJourneyActive) { androidx.compose.foundation.Canvas... }
# We want to replace it with OsmMapView

map_view = """
            OsmMapView(
                modifier = Modifier.fillMaxSize(),
                location = location,
                isJourneyActive = isJourneyActive,
                destinationLatLng = destinationLatLng,
                routePoints = routePoints
            )
"""

# Replace CanvasGridBackground and the following if (isJourneyActive) block
content = re.sub(r'CanvasGridBackground\(\)\s*if \(isJourneyActive\) \{[\s\S]*?\}\s*\}', map_view.strip(), content)
# Wait, let's just replace CanvasGridBackground() down to the end of the if(isJourneyActive) block if it exists
# Let's do a more robust replacement using string replace

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
