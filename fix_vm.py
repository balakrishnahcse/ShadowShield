with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    lines = f.readlines()

new_lines = []
skip = False
for i, line in enumerate(lines):
    # Skip duplicates
    if i >= 581 and i <= 585:
        continue
    if i >= 1096 and i <= 1111:
        continue
    new_lines.append(line)

with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'w') as f:
    f.writelines(new_lines)
