import os

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Add startLocationUpdates() when permissions are granted
content = content.replace('mainViewModel.startFallDetectionService()', 'mainViewModel.startFallDetectionService()\n                    mainViewModel.startLocationUpdates()')

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)
