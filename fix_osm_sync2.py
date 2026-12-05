import re
with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

content = re.sub(
    r'    // Explicitly initialize OSMDroid configuration before ANY MapView interaction\s*LaunchedEffect\(Unit\) \{\s*val prefs = PreferenceManager\.getDefaultSharedPreferences\(context\)\s*Configuration\.getInstance\(\)\.load\(context, prefs\)\s*Configuration\.getInstance\(\)\.userAgentValue = "SafeWalkApp/1\.0"\s*\}\s*val mapView = remember \{\s*MapView\(context\)\.apply \{\s*setTileSource\(org\.osmdroid\.tileprovider\.tilesource\.TileSourceFactory\.WIKIMEDIA\)',
    r'''    val mapView = remember {
        // Explicitly initialize OSMDroid configuration synchronously before ANY MapView interaction
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        Configuration.getInstance().load(context, prefs)
        Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"
        
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)''',
    content
)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
