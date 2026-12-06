# Dot Entwicklungsbereich

In Nebula Command öffnet **Dot Entwicklungsbereich** die drei Reiter Computer,
Workspace und Web. Der bestehende Auftragschat, Autonomie-Schalter und Draft-PR-Fluss
bleiben die einzige Stelle für Entwicklungsaufträge und Mutationen.

- **Computer:** Im eigenen Codespace Port 8000 privat lassen und die HTTPS-Portadresse
  von Agent Canvas in den Android-Einstellungen hinterlegen. Die App akzeptiert nur
  die Origin eines GitHub-Codespaces-Ports 8000 ohne Pfade oder Anmeldedaten. Sie
  öffnet den Computer extern, ohne GitHub-Token oder Canvas-Key. Port-Privatsphäre,
  Authentisierung, Dateisystem und Rechenrechte liegen beim Codespace und Agent Canvas;
  es wird kein eigener Container, Terminaldienst oder privilegierter Hostzugriff erzeugt.
- **Workspace:** Die Android-App liest Läufe des konfigurierten Steuer-Repos über die
  bestehende GitHub-Anbindung. Die Ergebnisse sind nicht nach Ziel-Repos gefiltert.
  GitHub zeigt die Details und vorhandenen Artefakte zum tatsächlichen Run.
- **Web:** Verknüpft die konfigurierte Live-App und vorhandene GitHub-Builds. Der unten
  gebaute Web-Client ist der Entwicklungsbereich selbst und kein Build eines fremden
  Zielprojekts oder ein Ersatz für dessen CI.

## Web-Ausgabe lokal starten

```sh
python3 scripts/build_dot_web.py
python3 -m http.server 8765 --bind 127.0.0.1 --directory dist/dot-workspace
```

Danach http://127.0.0.1:8765 öffnen. Das Archiv `dist/dot-workspace-web.zip` enthält
ausschließlich die drei statischen Frontend-Dateien. Der Web-Client liest öffentliche
GitHub-Läufe ohne Token auf ausdrücklichen Klick; für private Läufe geht er zu GitHub.
Canvas- und Vorschau-URLs werden weder im Build gespeichert noch an die GitHub-API
weitergegeben. Die Web-Ausgabe startet keine Aufträge oder Deployments.

```sh
node --test dot-web/workspace.test.mjs
cd android && ./gradlew testDebugUnitTest assembleDebug
```
