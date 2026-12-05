with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

# isOsmdroidTileProviderNetworkState caused an error before, let's remove it
content = content.replace('Configuration.getInstance().isOsmdroidTileProviderNetworkState = true // Might not exist on old versions, but safe to try if it compiles', '')

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
