import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# 1. Fix missing brace for selectOriginPlace
content = re.sub(
    r'updateRoute\(\)\s*\}\s*fun searchPlaces',
    'updateRoute()\n        }\n    }\n\n    fun searchPlaces',
    content
)

# 2. Fix decode method call (remove , 5)
content = content.replace('PolylineDecoder.decode(route.geometry, 5)', 'PolylineDecoder.decode(route.geometry)')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
