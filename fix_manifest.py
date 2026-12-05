import re

with open('app/src/main/AndroidManifest.xml', 'r') as f:
    content = f.read()

content = content.replace('<meta-data\n        <activity', '<activity')
content = content.replace('android:usesCleartextTraffic="true"\n        android:fullBackupContent', 'android:usesCleartextTraffic="true"\n        android:name=".ShadowShieldApplication"\n        android:fullBackupContent')

with open('app/src/main/AndroidManifest.xml', 'w') as f:
    f.write(content)
