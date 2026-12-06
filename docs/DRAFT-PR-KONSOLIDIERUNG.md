# Konsolidierung der offenen OpenHands-Devbox-Entwürfe

Ausgangspunkt: `246afdf` (PR #58 bereits in `main`). Der aktuelle
Swarm-Deck-Standard und die Auftragsgrenzen der App bleiben erhalten.

| Entwürfe | Umgang |
| --- | --- |
| #58 | Der ausgewählte Swarm-Deck-/Dot-Stand wurde auf `main` gemergt. |
| #56 | Der identische Null-Safety-Fix für Swarm-Warnungen war in #58 enthalten; #56 wurde ohne zusätzlichen Code-Diff gemergt. |
| #3, #21, #24, #35 | Refactoring-Skill, Android-Test-Gate und Ziel-Owner-Zuordnung sind im heutigen Stand über andere Merges abgedeckt. |
| #7, #11, #20, #26, #27, #30 | Ziel-Checkout, Clean-Merge-Gate und strukturierte Werkzeugprüfung sind bereits im heutigen Stand abgedeckt. Alte Stacks oder Konflikte nicht erneut übernehmen. |
| #34, #50, #51, #57 | Nützliche Teile neu auf den heutigen Stand gesetzt: Vorschau-Status, Gratis-Routen-Nachweis, lokale Pack-Auswahl und Sprintbericht. Die historischen Gesamt-Diffs werden nicht gemergt. |
| #29, #36, #45–48, #55 | Ältere Oberfläche, eigener Zweig oder Vorläufer. Der ausgewählte Swarm-Deck-/Chat-Stand wird nicht durch ältere Screens oder Platzhalter ersetzt. |
| #49, #53 | Das alte Zehn-Rollen-Profil wird nicht retargeted. Es ist an einen veralteten Stack gebunden und nicht gegen den aktuellen Runner und Android-Client nachgewiesen. |
| #52 | Der alte Selbstreparatur-Workflow enthält ungültiges YAML und duplizierte Lauf-/GitHub-Blöcke. Nicht übernehmen. |

Keine PR-Akten oder Branches löschen, keine Release- oder Schutzregeln ändern.
Ein grüner Test auf dem alten Head oder einem Zwischenzweig belegt keinen
Merge gegen das heutige `main`.
