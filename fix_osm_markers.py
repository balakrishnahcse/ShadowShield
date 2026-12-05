import re

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'r') as f:
    content = f.read()

new_imports = """
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
"""

content = content.replace("import android.graphics.Color", "import android.graphics.Color" + new_imports)

marker_helper = """
    }

    // Helper to create circle markers like the screenshot
    fun createCircleMarkerIcon(context: Context, colorInt: Int): BitmapDrawable {
        val size = 60
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val radius = size / 2f - 4f
        canvas.drawCircle(size / 2f, size / 2f, radius, paint)
        canvas.drawCircle(size / 2f, size / 2f, radius, borderPaint)
        return BitmapDrawable(context.resources, bitmap)
    }

    LaunchedEffect
"""

content = content.replace("    }\n\n    LaunchedEffect", marker_helper)

markers_code = """
        if (originLatLng != null) {
            val originMarker = Marker(mapView).apply {
                position = GeoPoint(originLatLng.latitude, originLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = createCircleMarkerIcon(context, android.graphics.Color.GREEN)
                title = "Origin"
            }
            mapView.overlays.add(originMarker)
        }
        
        if (destinationLatLng != null) {
            val destMarker = Marker(mapView).apply {
                position = GeoPoint(destinationLatLng.latitude, destinationLatLng.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = createCircleMarkerIcon(context, android.graphics.Color.RED)
                title = destination
            }
            mapView.overlays.add(destMarker)
        }
"""

content = re.sub(
    r'if \(originLatLng != null\) \{.*?mapView\.overlays\.add\(destMarker\)\s*\}',
    markers_code.strip(),
    content,
    flags=re.DOTALL
)

with open('app/src/main/java/com/example/ui/screens/OsmMapView.kt', 'w') as f:
    f.write(content)
