import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

content = re.sub(r'\}\s*\}\s*\}\s*fun clearRoute\(\) \{', '} } fun clearRoute() {', content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
