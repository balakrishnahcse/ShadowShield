import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# I will find the exact text of selectOriginPlace
content = re.sub(
    r'fun selectOriginPlace\(.*?\}',
    '',
    content,
    flags=re.DOTALL
)

print("done")
