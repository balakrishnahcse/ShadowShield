import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Fix the missing brace block
broken_block = """val speed = if (location.hasSpeed()) location.speed * 3.6f else 0f
                    _currentSpeed.value = speed
                    if (_isJourneyActive.value) {
                        if (speed > 80f) {
                            _safetyLevel.value = "High"
                        } else if (speed >= 40f) {
                            _safetyLevel.value = "Medium"
                        } else {
                            _safetyLevel.value = "Low"
                        }"""
fixed_block = """val speed = if (location.hasSpeed()) location.speed * 3.6f else 0f
                    _currentSpeed.value = speed
                    if (_isJourneyActive.value) {
                        if (speed > 80f) {
                            _safetyLevel.value = "High"
                        } else if (speed >= 40f) {
                            _safetyLevel.value = "Medium"
                        } else {
                            _safetyLevel.value = "Low"
                        }
                    }"""

content = content.replace(broken_block, fixed_block)
with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
