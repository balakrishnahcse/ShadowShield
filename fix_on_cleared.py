with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Remove the one I added
to_remove = """    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }
"""
content = content.replace(to_remove, "")

# Add to the existing one
content = content.replace('    override fun onCleared() {\n        super.onCleared()', '    override fun onCleared() {\n        super.onCleared()\n        tts?.stop()\n        tts?.shutdown()')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
