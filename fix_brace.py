import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Replace conflicting declarations we just added
content = content.replace('''    private val _routeSteps = MutableStateFlow<List<com.example.network.OsrmStep>>(emptyList())
    private var journeyTimerJob: kotlinx.coroutines.Job? = null
    private var deviationWarningCount = 0''', '')

# Replace the extra closing brace before selectDestinationPlace
content = content.replace('''    }
    }
    fun clearRoute() {''', '''    }
    fun clearRoute() {''')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

