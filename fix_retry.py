import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

content = content.replace(
    "val fallDetectionService = com.example.service.FallDetectionService.getInstance()\\n        fallDetectionService?.startLocationUpdates()",
    "startLocationUpdates()"
)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
