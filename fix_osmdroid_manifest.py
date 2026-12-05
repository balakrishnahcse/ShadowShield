import re

with open('app/src/main/AndroidManifest.xml', 'r') as f:
    content = f.read()

# Make sure we have the required permissions for OSMDroid to cache properly and work fully
new_perms = """
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28"/>
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
"""

if "WRITE_EXTERNAL_STORAGE" not in content:
    content = content.replace('<uses-permission android:name="android.permission.INTERNET" />', '<uses-permission android:name="android.permission.INTERNET" />\n' + new_perms)

with open('app/src/main/AndroidManifest.xml', 'w') as f:
    f.write(content)
