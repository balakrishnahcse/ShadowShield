import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# Let's try one more fallback to WIKIMEDIA tiles instead of MAPNIK, as Wikimedia might not block the datacenter IP as aggressively.
replacement = """    val mapView = remember {
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.WIKIMEDIA)
            setMultiTouchControls(true)
            post {
                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            }
            controller.setZoom(15.0)
        }
    }"""

content = re.sub(r'    val mapView = remember \{\n.*?controller\.setZoom\(15\.0\)\n        \}\n    \}', replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
