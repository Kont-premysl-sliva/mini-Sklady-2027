import re

with open('app/src/main/java/com/example/ui/SkladDetailScreen.kt', 'r') as f:
    content = f.read()

content = content.replace("        }\n    }\n    LaunchedEffect", "    LaunchedEffect")
content = content.replace("        }\n    }\n    Scaffold", "    }\n    Scaffold")

with open('app/src/main/java/com/example/ui/SkladDetailScreen.kt', 'w') as f:
    f.write(content)
