package com.example.utils

import org.osmdroid.util.GeoPoint

object PolylineDecoder {
    private val geoJsonCoordPairRegex = Regex(
        """\[\s*(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)\s*,\s*(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)(?:\s*,\s*-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)?\s*]"""
    )

    /**
     * Decodes either a GeoJSON LineString coordinate structure (`{"type":"LineString","coordinates":[[lon,lat],...]}`)
     * or a standard OSRM/Google encoded polyline string into a list of [GeoPoint] (`latitude, longitude`).
     */
    fun decode(encoded: String): List<GeoPoint> {
        val trimmed = encoded.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return decodeGeoJson(trimmed)
        }
        return decodeEncodedPolyline(trimmed)
    }

    fun decodeGeoJson(geoJson: String): List<GeoPoint> {
        val points = ArrayList<GeoPoint>()
        for (match in geoJsonCoordPairRegex.findAll(geoJson)) {
            val lon = match.groupValues[1].toDoubleOrNull() ?: continue
            val lat = match.groupValues[2].toDoubleOrNull() ?: continue
            if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                points.add(GeoPoint(lat, lon))
            }
        }
        return points
    }

    private fun decodeEncodedPolyline(encoded: String): List<GeoPoint> {
        val poly = ArrayList<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        try {
            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or (b and 0x1f shl shift)
                    shift += 5
                } while (b >= 0x20 && index < len)
                val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
                lat += dlat

                shift = 0
                result = 0
                do {
                    if (index >= len) break
                    b = encoded[index++].code - 63
                    result = result or (b and 0x1f shl shift)
                    shift += 5
                } while (b >= 0x20 && index < len)
                val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
                lng += dlng

                val p = GeoPoint((lat / 1E5), (lng / 1E5))
                poly.add(p)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return poly
    }
}

