import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Add missing imports if they don't exist
imports = """
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.FirebaseFirestore
"""

if "import com.google.android.gms.maps.model.LatLng" not in content:
    content = content.replace('import androidx.lifecycle.ViewModel', imports + '\nimport androidx.lifecycle.ViewModel')

# Remove duplicate _currentSpeed declarations we added
content = re.sub(r'    private val _currentSpeed = MutableStateFlow\("0\.0 mph"\)\n    val currentSpeed: StateFlow<String> = _currentSpeed\n', '', content)
content = re.sub(r'_currentSpeed\.value = String\.format\("\%\.1f mph", speedMph\)', '', content)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)

print("Fixed imports and duplicate state flows.")
