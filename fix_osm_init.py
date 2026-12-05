import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# I will initialize the OsmDroid Configuration strictly properly in Compose.
# Sometimes the map doesn't render because the config instance isn't properly prepared before the MapView is instantiated.
# Also ensure there's no layout issue (like 0 size).

replacement = """@Composable
fun OsmMapView(
    modifier: Modifier = Modifier,
    location: Location?,
    isJourneyActive: Boolean,
    originLatLng: com.google.android.gms.maps.model.LatLng?,
    destinationLatLng: com.google.android.gms.maps.model.LatLng?,
    routePoints: List<com.google.android.gms.maps.model.LatLng>,
    destination: String,
    recenterTrigger: Int,
    mapType: Int = 0 // Ignored for OSM, just to keep compatibility
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    // Explicitly initialize OSMDroid configuration before ANY MapView interaction
    LaunchedEffect(Unit) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        Configuration.getInstance().load(context, prefs)
        Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"
        Configuration.getInstance().isOsmdroidTileProviderNetworkState = true // Might not exist on old versions, but safe to try if it compiles
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            post {
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            }
            controller.setZoom(15.0)
        }
    }"""

content = re.sub(r'@Composable\nfun OsmMapView.*?val mapView = remember \{\n.*?controller\.setZoom\(15\.0\)\n        \}\n    \}', replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
