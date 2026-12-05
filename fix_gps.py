import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Fix LocationRequest to 1s
old_loc = r'LocationRequest\.Builder\(Priority\.PRIORITY_HIGH_ACCURACY, 10000\)\s*\.setMinUpdateIntervalMillis\(5000\)'
new_loc = r'LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)\n            .setMinUpdateIntervalMillis(1000)'
content = re.sub(old_loc, new_loc, content)

# Fix Speed Logic
old_speed = r'val speed = if \(location\.hasSpeed\(\) && location\.accuracy < 50f\) location\.speed \* 3\.6f else 0f\s*_currentSpeed\.value = speed\s*if \(_isJourneyActive\.value\) \{\s*if \(speed > 80f\) \{\s*_safetyLevel\.value = "High Risk \(Speeding\)"\s*\} else if \(speed > 0f\) \{\s*_safetyLevel\.value = "Moving Safely"\s*\} else \{\s*_safetyLevel\.value = "Stationary"\s*\}'
new_speed = """val speed = if (location.hasSpeed()) location.speed * 3.6f else 0f
                    _currentSpeed.value = speed
                    if (_isJourneyActive.value) {
                        if (speed > 80f) {
                            _safetyLevel.value = "High"
                        } else if (speed >= 40f) {
                            _safetyLevel.value = "Medium"
                        } else {
                            _safetyLevel.value = "Low"
                        }"""
content = re.sub(old_speed, new_speed, content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
