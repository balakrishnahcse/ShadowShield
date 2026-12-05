with open('app/src/main/java/com/example/viewmodel/MainViewModel.kt', 'r') as f:
    lines = f.readlines()

balance = 0
for i, line in enumerate(lines):
    balance += line.count('{')
    balance -= line.count('}')
    if balance == 0 and i > 50:
        print(f"Balance hit 0 at line {i+1}: {line.strip()}")
