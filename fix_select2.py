import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

content = content.replace('''            _originSearchResults.value = emptyList()
            updateRoute()
        }
        fun searchPlaces(query: String) {''', '''            _originSearchResults.value = emptyList()
            updateRoute()
        }
    }
    
    fun searchPlaces(query: String) {''')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
