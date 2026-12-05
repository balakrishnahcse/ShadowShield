with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

target = """    // Explicitly initialize OSMDroid configuration before ANY MapView interaction
    LaunchedEffect(Unit) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        Configuration.getInstance().load(context, prefs)
        Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"
            }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.WIKIMEDIA)
            setMultiTouchControls(true)
            post {
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            }
            controller.setZoom(15.0)
        }
    }"""

replacement = """    val mapView = remember {
        // Explicitly initialize OSMDroid configuration synchronously before ANY MapView interaction
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        Configuration.getInstance().load(context, prefs)
        Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"
        
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            post {
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            }
            controller.setZoom(15.0)
        }
    }"""

content = content.replace(target, replacement)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
