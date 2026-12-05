import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Remove the periodic 30-sec updateRoute
content = re.sub(r'if \(System\.currentTimeMillis\(\) % 30000 < 5000\) \{\s*updateRoute\(\)\s*\}', '// Only update route on significant deviation to save Google API quota', content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
