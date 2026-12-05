import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add permissions imports
imports = """
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.widget.Toast
"""

if "import android.Manifest" not in content:
    content = content.replace("import androidx.compose.ui.platform.LocalContext", "import androidx.compose.ui.platform.LocalContext\n" + imports)

# Request permissions in the Composable
permission_code = """
    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true || 
                                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocationPermission) {
            mainViewModel.startLocationUpdates()
        } else {
            Toast.makeText(context, "Location permission required for Safe Route", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        } else {
            mainViewModel.startLocationUpdates()
        }
    }
"""

if "val permissionLauncher =" not in content:
    content = content.replace(
        "val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()",
        "val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()\n" + permission_code
    )

# Make Map default view instead of Grid
content = content.replace(
    "var showMapOnly by remember { mutableStateOf(false) }",
    "var showMapOnly by remember { mutableStateOf(true) } // Changed to default map view to avoid empty screen confusion"
)

content = content.replace(
    "if (showMapOnly || isJourneyActive || destinationLatLng != null) {",
    "if (true) { // Always show map as background"
)

# In the error cases where API key is not configured, Retrofit calls fail. We can show a toast.
# We'll add a check in MainViewModel later, but for now we'll make sure "My Current Location" field is clickable to recenter.

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
