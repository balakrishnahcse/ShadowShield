import re

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    lines = f.readlines()

new_lines = []
skip = False
for i, line in enumerate(lines):
    if line.strip().startswith('fun selectOriginPlace(primaryText: String, lat: String, lon: String) {'):
        skip = True
        new_lines.append('''    fun selectOriginPlace(primaryText: String, lat: String, lon: String) {
        val latD = lat.toDoubleOrNull()
        val lonD = lon.toDoubleOrNull()
        if (latD != null && lonD != null) {
            _originGeoPoint.value = org.osmdroid.util.GeoPoint(latD, lonD)
            _origin.value = primaryText.split(",")[0]
            _originSearchResults.value = emptyList()
            updateRoute()
        }
    }\n''')
        continue
    if skip:
        if i + 1 < len(lines) and line.strip() == '}' and lines[i+1].strip() == 'private fun updateRoute() {':
            skip = False
        continue
    new_lines.append(line)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.writelines(new_lines)
