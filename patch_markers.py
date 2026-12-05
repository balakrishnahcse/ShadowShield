import os, re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# I need to add origin/destination markers. Wait, marker layer already exists.
# Let's find marker logic
marker_logic = """                val markerFeatures = mutableListOf<org.maplibre.geojson.Feature>()
                destinationLatLng?.let {
                    val pt = org.maplibre.geojson.Point.fromLngLat(it.longitude, it.latitude)
                    val feat = org.maplibre.geojson.Feature.fromGeometry(pt)
                    feat.addStringProperty("title", destination)
                    markerFeatures.add(feat)
                }
                nearbyPlaces.forEach { place ->
                    val pt = org.maplibre.geojson.Point.fromLngLat(place.lon.toDouble(), place.lat.toDouble())
                    val feat = org.maplibre.geojson.Feature.fromGeometry(pt)
                    feat.addStringProperty("title", place.displayName)
                    feat.addStringProperty("type", place.type)
                    markerFeatures.add(feat)
                }"""

new_marker_logic = """                val markerFeatures = mutableListOf<org.maplibre.geojson.Feature>()
                destinationLatLng?.let {
                    val pt = org.maplibre.geojson.Point.fromLngLat(it.longitude, it.latitude)
                    val feat = org.maplibre.geojson.Feature.fromGeometry(pt)
                    feat.addStringProperty("title", destination)
                    feat.addStringProperty("color", "red")
                    markerFeatures.add(feat)
                }
                if (routePoints.isNotEmpty()) {
                    val startPt = routePoints.first()
                    val pt = org.maplibre.geojson.Point.fromLngLat(startPt.longitude, startPt.latitude)
                    val feat = org.maplibre.geojson.Feature.fromGeometry(pt)
                    feat.addStringProperty("title", "Start")
                    feat.addStringProperty("color", "green")
                    markerFeatures.add(feat)
                }
                nearbyPlaces.forEach { place ->
                    val pt = org.maplibre.geojson.Point.fromLngLat(place.lon.toDouble(), place.lat.toDouble())
                    val feat = org.maplibre.geojson.Feature.fromGeometry(pt)
                    feat.addStringProperty("title", place.displayName)
                    feat.addStringProperty("type", place.type)
                    feat.addStringProperty("color", "red")
                    markerFeatures.add(feat)
                }"""

content = content.replace(marker_logic, new_marker_logic)

# Update layer colors based on "color" property
old_layer = """                    val layer = org.maplibre.android.style.layers.CircleLayer("marker-layer", "marker-source").withProperties(
                        org.maplibre.android.style.layers.PropertyFactory.circleRadius(8f),
                        org.maplibre.android.style.layers.PropertyFactory.circleColor(android.graphics.Color.RED),
                        org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
                        org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth(2f)
                    )"""

new_layer = """                    val layer = org.maplibre.android.style.layers.CircleLayer("marker-layer", "marker-source").withProperties(
                        org.maplibre.android.style.layers.PropertyFactory.circleRadius(8f),
                        org.maplibre.android.style.layers.PropertyFactory.circleColor(org.maplibre.android.style.expressions.Expression.match(
                            org.maplibre.android.style.expressions.Expression.get("color"),
                            org.maplibre.android.style.expressions.Expression.color(android.graphics.Color.RED),
                            org.maplibre.android.style.expressions.Expression.stop("green", org.maplibre.android.style.expressions.Expression.color(android.graphics.Color.GREEN))
                        )),
                        org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
                        org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth(2f)
                    )"""

content = content.replace(old_layer, new_layer)

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)

