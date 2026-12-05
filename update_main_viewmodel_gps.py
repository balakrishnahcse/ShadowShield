import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

retry_gps_fn = """
    fun retryGpsConnection() {
        // Attempt to restart location updates
        val fallDetectionService = com.example.service.FallDetectionService.getInstance()
        fallDetectionService?.startLocationUpdates()
    }
"""

if "fun retryGpsConnection()" not in content:
    content = content.replace("fun endJourneyManual() {", retry_gps_fn + "\n    fun endJourneyManual() {")

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
