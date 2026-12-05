import os

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    content = f.read()

# Change distance to kilometers
content = content.replace('val miles = route.distance * 0.000621371', 'val km = route.distance / 1000.0')
content = content.replace('String.format("%.1f mi", miles)', 'String.format("%.1f km", km)')
content = content.replace('String.format("%.1f mi", firstStep.distance * 0.000621371)', 'String.format("%.1f km", firstStep.distance / 1000.0)')

# Change speedometer to km/h? "speedometer accelertometer to test the speed of vehicle" -> user didn't specify units but km is consistent.
# Wait, let's keep the speedometer in km/h to match kilometers away.
with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.write(content)
