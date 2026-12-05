import os
for root, dirs, files in os.walk('.'):
    for file in files:
        if file == 'SafeRouteScreen.kt':
            print("Found SafeRouteScreen.kt")
