with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

old_bbox = """        } else if (originLatLng != null && destinationLatLng != null && !isJourneyActive) {
            val start = GeoPoint(originLatLng.latitude, originLatLng.longitude)
            val end = GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude)
            
            // Simple bounding box logic for OSM
            val minLat = minOf(start.latitude, end.latitude)
            val maxLat = maxOf(start.latitude, end.latitude)
            val minLon = minOf(start.longitude, end.longitude)
            val maxLon = maxOf(start.longitude, end.longitude)
            
            val boundingBox = org.osmdroid.util.BoundingBox(maxLat, maxLon, minLat, minLon)
            mapView.zoomToBoundingBox(boundingBox, true, 100)"""

new_bbox = """        } else if (originLatLng != null && destinationLatLng != null && !isJourneyActive) {
            // Better bounding box logic for OSM using full route
            val allPoints = mutableListOf<GeoPoint>()
            allPoints.add(GeoPoint(originLatLng.latitude, originLatLng.longitude))
            allPoints.add(GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude))
            routePoints.forEach { allPoints.add(GeoPoint(it.latitude, it.longitude)) }
            
            val minLat = allPoints.minOf { it.latitude }
            val maxLat = allPoints.maxOf { it.latitude }
            val minLon = allPoints.minOf { it.longitude }
            val maxLon = allPoints.maxOf { it.longitude }
            
            // Add slight padding to the bounding box visually
            val latPadding = (maxLat - minLat) * 0.1
            val lonPadding = (maxLon - minLon) * 0.1
            
            val boundingBox = org.osmdroid.util.BoundingBox(
                maxLat + latPadding, 
                maxLon + lonPadding, 
                minLat - latPadding, 
                minLon - lonPadding
            )
            
            // zoomToBoundingBox might require the view to be fully measured.
            // Using a post helps ensure it runs after layout
            mapView.post {
                mapView.zoomToBoundingBox(boundingBox, true, 150)
            }"""

content = content.replace(old_bbox, new_bbox)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
