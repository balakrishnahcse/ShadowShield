import re

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'r') as f:
    content = f.read()

# Add permissions imports
imports = """
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
"""

if "import android.Manifest" not in content:
    content = content.replace("import android.location.Location", "import android.location.Location\n" + imports)

# Check permission
permission_check = """
    val hasLocationPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
"""

if "hasLocationPermission" not in content:
    content = content.replace(
        "val cameraPositionState = rememberCameraPositionState",
        permission_check + "\n    val cameraPositionState = rememberCameraPositionState"
    )

content = content.replace(
    "MapProperties(isMyLocationEnabled = true",
    "MapProperties(isMyLocationEnabled = hasLocationPermission"
)

with open('app/src/main/java/com/example/ui/screens/GoogleMapView.kt', 'w') as f:
    f.write(content)
