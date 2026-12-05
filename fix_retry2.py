import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

content = re.sub(
    r'val fallDetectionService.*?\n\s*fallDetectionService\?\.startLocationUpdates\(\)',
    'startLocationUpdates()',
    content,
    flags=re.MULTILINE
)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
