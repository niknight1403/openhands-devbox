## OpenHands Devbox 1.5.0

- **Stabiler Live-Agent:** Route-Fehler werden für HTTP 402, HTTP 429, Authentifizierung, Nichtverfügbarkeit, Netzwerkfehler und fehlendes Tool-Calling eindeutig klassifiziert.
- **Robuster Fallback:** Kostenlose Routen werden nach Zahlungs-, Rate-Limit- und Tool-Calling-Fehlern sauber geprüft und ausgeschlossen.
- **Reproduzierbare Tests:** Python-Abhängigkeiten, Android-SDK-Prüfungen und E2E-Grundgerüst wurden für reproduzierbare Builds und Diagnostik verbessert.

- **Swarm Deck & Dot-Arbeitsbereich:** Chat, Live-Workflow und Workspace in der Android-App; Atlas und Arbeitsbereich als statische Web-Oberfläche.
- **Kostenlose Alternativen:** Kilo nur für ausdrücklich freigegebene öffentliche Projekte; ein Modell zählt erst nach einem erfolgreichen Antwort- und Werkzeugtest. Optionaler zentraler Free Route Hunter; kein kostenpflichtiger Ausweichweg in den Devbox-Workflows.
- **Werkzeug-Packs:** Lokale Vorschau mit Prüfsummen; die Installation erhält vorhandene Skills und bricht bei Konflikten ab.
- **Statusanzeige:** Alte oder unvollständige Prüfergebnisse werden nicht als bereit angezeigt.

### Downloads

- **Android:** Debug-signierte APK, kein Play-Store-Build. Bei abweichender Signatur lässt sich die neue APK nicht über die alte installieren. Vor einer Deinstallation lokale Daten sichern.
- **Web:** ZIP entpacken und den Ordner `dot-web` über einen statischen HTTP-Server bereitstellen (zum Beispiel `python3 -m http.server 8080 --directory dot-web` im entpackten Verzeichnis). Es wird kein Hosting aktiviert.
- **Prüfsummen:** Mit `sha256sum -c SHA256SUMS.txt` im Download-Ordner prüfen.
