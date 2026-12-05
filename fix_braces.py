import re
with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

pattern = r'catch \(e: Exception\) \{\s*Log\.e\("SafeWalk", "Directions API failed", e\)\s*\}\s*\}\s*\}\s*\}\s*\}'
replacement = """catch (e: Exception) {
                Log.e("SafeWalk", "Directions API failed", e)
            }
        }
    }"""
content = re.sub(pattern, replacement, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
