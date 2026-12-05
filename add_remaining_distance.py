import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add calculateRemainingDistance
calc_dist = """
    private fun calculateRemainingDistance(currentLoc: Location, polyline: List<LatLng>): Double {
        if (polyline.size < 2) return 0.0
        
        var minDistance = Double.MAX_VALUE
        var closestSegmentIndex = 0
        
        // Find closest segment
        for (i in 0 until polyline.size - 1) {
            val p1 = polyline[i]
            val p2 = polyline[i + 1]
            val dist = distanceToSegment(currentLoc.latitude, currentLoc.longitude, p1.latitude, p1.longitude, p2.latitude, p2.longitude)
            if (dist < minDistance) {
                minDistance = dist
                closestSegmentIndex = i
            }
        }
        
        // Calculate distance from current loc to end of closest segment
        val closestP2 = polyline[closestSegmentIndex + 1]
        val results = FloatArray(1)
        Location.distanceBetween(currentLoc.latitude, currentLoc.longitude, closestP2.latitude, closestP2.longitude, results)
        var totalRemainingMeters = results[0].toDouble()
        
        // Add distances of remaining segments
        for (i in closestSegmentIndex + 1 until polyline.size - 1) {
            val p1 = polyline[i]
            val p2 = polyline[i + 1]
            Location.distanceBetween(p1.latitude, p1.longitude, p2.latitude, p2.longitude, results)
            totalRemainingMeters += results[0]
        }
        
        return totalRemainingMeters / 1000.0
    }
"""

if "fun calculateRemainingDistance" not in content:
    content = content.replace("private fun isLocationOnPath(", calc_dist + "\n    private fun isLocationOnPath(")

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
