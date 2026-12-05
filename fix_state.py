import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

missing_state = """
    private val _routeSteps = MutableStateFlow<List<com.example.network.OsrmStep>>(emptyList())
    private var journeyTimerJob: kotlinx.coroutines.Job? = null
    private var deviationWarningCount = 0
"""
content = content.replace('    private val _routeStepText = MutableStateFlow("Turn right onto Elm Street")', missing_state + '\n    private val _routeStepText = MutableStateFlow("Turn right onto Elm Street")')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

