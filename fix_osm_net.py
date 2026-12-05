import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

replacement = """        Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context))
        Configuration.getInstance().userAgentValue = "SafeWalkApp/1.0"
        
        MapView(context).apply {
            setTileSource(TileSourceFactory.DEFAULT_TILE_SOURCE)
            setMultiTouchControls(true)
            setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            controller.setZoom(15.0)
        }"""

content = re.sub(r'        Configuration\.getInstance\(\)\.load\(context, PreferenceManager.*?controller\.setZoom\(15\.0\)\n        \}', replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
