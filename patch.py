with open("app/src/main/java/com/example/ui/KojeDetailScreen.kt", "r") as f:
    lines = f.readlines()

new_lines = lines[:-2] + [
    "                    }\n",
    "                }\n",
    "            }\n",
    "        }\n",
    "    }\n",
    "}\n"
]

with open("app/src/main/java/com/example/ui/KojeDetailScreen.kt", "w") as f:
    f.writelines(new_lines)
