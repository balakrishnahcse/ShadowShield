import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

content = content.replace('    fun selectDestinationPlace', '    fun setTravelMode(mode: String) {\n        _travelMode.value = mode\n        updateRoute()\n    }\n\n    fun selectDestinationPlace')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
