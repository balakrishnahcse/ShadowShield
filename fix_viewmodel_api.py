import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Expose API Error state
if "val apiErrorMessage" not in content:
    content = content.replace(
        "private val _placesSearchResults = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())",
        "private val _apiErrorMessage = MutableStateFlow<String?>(null)\n    val apiErrorMessage: StateFlow<String?> = _apiErrorMessage\n\n    private val _placesSearchResults = MutableStateFlow<List<com.example.network.NominatimResult>>(emptyList())"
    )

    # In searchPlaces catch block
    content = re.sub(
        r'catch \(e: Exception\) \{\n\s*Log.e\("SafeWalk", "Google Places API failed", e\)\n\s*\}',
        'catch (e: Exception) {\n                Log.e("SafeWalk", "Google Places API failed", e)\n                _apiErrorMessage.value = "Google API Error: Check API Key in Secrets"\n            }',
        content
    )

    # In selectDestinationPlace catch block
    content = re.sub(
        r'catch \(e: Exception\) \{\n\s*Log.e\("SafeWalk", "Place details failed", e\)\n\s*\}',
        'catch (e: Exception) {\n                    Log.e("SafeWalk", "Place details failed", e)\n                    _apiErrorMessage.value = "Google API Error: Check API Key in Secrets"\n                }',
        content
    )

    # In fetchDirections catch block
    content = re.sub(
        r'catch \(e: Exception\) \{\n\s*Log.e\("SafeWalk", "Maps API fetch failed", e\)\n\s*\}',
        'catch (e: Exception) {\n                Log.e("SafeWalk", "Maps API fetch failed", e)\n                _apiErrorMessage.value = "Google API Error: Check API Key in Secrets"\n            }',
        content
    )

    # Function to clear api error
    content = content.replace("fun clearFirebaseSafeWalk() {", "fun clearApiError() { _apiErrorMessage.value = null }\n\n    private fun clearFirebaseSafeWalk() {")

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
