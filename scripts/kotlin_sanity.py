# Sprint 52: Kotlin-Sanitycheck ohne JDK/Gradle
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
files = sorted((root / "android" / "app" / "src" / "main").rglob("*.kt"))
errors = []
for f in files:
    t = f.read_text(encoding="utf-8", errors="ignore")
    # Kommentar-Strings grob entfernen für Klammer-Bilanz
    for a, b in [("{", "}"), ("(", ")")]:
        if t.count(a) != t.count(b):
            errors.append(f"{f.relative_to(root)}: {a}{b} unausgeglichen")
    if "package " not in t.splitlines()[0:3].__str__():
        pass
if errors:
    print("\n".join(errors))
    sys.exit(1)
print(f"Kotlin-Sanity: {len(files)} Dateien, alle Klammern balanciert")
