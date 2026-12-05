with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

imports = """
import com.google.android.gms.maps.model.LatLng
"""

if "import com.google.android.gms.maps.model.LatLng" not in content:
    content = content.replace('import androidx.lifecycle.AndroidViewModel', imports + 'import androidx.lifecycle.AndroidViewModel')

# The `FirebaseFirestore.getInstance().collection("users").doc(uid)` issue is because I imported `com.google.firebase.firestore.FirebaseFirestore` but the task await wasn't working. Wait, the await is working, but it says "Unresolved reference 'doc'". It's `document(uid)` not `doc(uid)` in Java/Kotlin. Wait, in Firestore it's `document(uid)`.
content = content.replace('.doc(', '.document(')

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
print("Fixed imports and doc -> document")
