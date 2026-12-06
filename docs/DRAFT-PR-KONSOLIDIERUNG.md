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

## Nacharbeit für die letzten fünf Entwürfe

- **#34:** Die Projektzentrale trennt Katalogprojekt, Modellroute und Gedächtnis.
  Eine veraltete Antwort wird beim Wechsel von Projekt oder Konto verworfen.
  Die bereits übernommene Vorschau bleibt unverändert.
- **#49/#53:** Das optionale Profil `swarm` verbindet Android und GitHub mit fünf
  echten sequenziellen Entwicklungsrollen. Start nur als manueller Auftrag im
  freigegebenen Projekt. Maximal acht Aufrufe, zwölf Minuten je Aufruf und
  ausschließlich Gratis-Routen. Kein Folgelauf oder automatischer Merge aus der App.
- **#52:** Statt eines pauschalen Neustarts wird nur ein klar erkannter lokaler
  Snapshot-E/A-Fehler höchstens einmal behoben, bevor die jeweilige Rolle startet.
  Zeitlimit, Signal oder unklarer Zustand lösen keinen Neustart aus.
- **#57:** Der normale APK-Workflow testet den installierten Build auf einem
  frischen Android-Emulator. Die UI-Prüfung navigiert durch Swarm, Chat,
  Repo-Lader, Workflow und Atlas, ohne einen Agentenauftrag zu starten oder
  Zugangsdaten zu benötigen.
