import re

with open('app/build.gradle.kts', 'r') as f:
    content = f.read()

# Add preference library
content = content.replace("implementation(libs.androidx.datastore.preferences)", "implementation(libs.androidx.datastore.preferences)\n  implementation(\"androidx.preference:preference-ktx:1.2.1\")")

with open('app/build.gradle.kts', 'w') as f:
    f.write(content)
