# Dot Entwicklungsbereich

In Nebula Command öffnet **Dot Entwicklungsbereich** die Reiter Atlas, Computer, Workspace und Web. Der bestehende Auftragschat, Autonomie-Schalter und Draft-PR-Fluss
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
ausschließlich die vier statischen Frontend-Dateien. Der Web-Client liest öffentliche
GitHub-Läufe ohne Token auf ausdrücklichen Klick; für private Läufe geht er zu GitHub.
Canvas- und Vorschau-URLs werden weder im Build gespeichert noch an die GitHub-API
weitergegeben. Die Web-Ausgabe startet keine Aufträge oder Deployments.

```sh
node --test dot-web/*.test.mjs
cd android && ./gradlew testDebugUnitTest assembleDebug
```


## Fähigkeitsatlas und sichere Automatik

- In Zentrale, Swarm und Android-Atlas visualisiert eine perspektivisch projizierte Orbit-Ansicht
  die Bereiche. Sie ist keine Live-Position von Agenten. Status, Routen und Werkzeuge stammen
  weiterhin aus dem konkreten GitHub-Auftrag bzw. aus dem geladenen Autopilot-Bericht. Die
  Bewegung lässt sich pausieren und bleibt bei deaktivierten Systemanimationen statisch.
- Der Web-Atlas aktiviert nach Opt-in lokal mitgelieferte Ansichts-Packs, wenn ihre Voraussetzungen
  erfüllt sind. Neue Eingaben oder ein Repo-Wechsel machen alte Laufnachweise ungültig. Der
  Schalter speichert nur die Präferenz, keine URL, keinen Lauf und kein Token. Ein validierter
  Link bestätigt nur das Format, nicht den Zugang oder die Erreichbarkeit.
- Das klassische **Variantenlabor** vergleicht tatsächliche, abgerufene GitHub-Läufe. Der
  Laufzeit-Median ist eine Näherung aus Start und letzter Aktualisierung abgeschlossener Läufe,
  nicht die Summe ihrer Joblaufzeiten. Es startet keine Experimente und nutzt keine Quantenhardware.
- Das versionierte Atlas-Skill kommt mit dem vorhandenen **Entwicklungspack** in freigegebene
  Zielprojekte. Es beschreibt Bedarf, Funktionsprüfung, begrenzte Alternative und Nachweis. Die
  vorhandene Pack-Kopie überschreibt installierte Skills nicht. Keine neue Workflow-Mutation.
- Fremde Plugins, Anbieterzugänge, Shell-Rechte und kostenpflichtige Integrationen werden durch
  die Web-Automatik nicht installiert oder freigeschaltet. Eine Android-Werkzeugprüfung startet
  nur nach bewusster Bestätigung den bestehenden GitHub-Autopilot und kann Kontingent verbrauchen.

### Werkzeug-Packs vorab prüfen

`python3 scripts/werkzeug_packs.py --list` zeigt die lokalen Packs.
`python3 scripts/werkzeug_packs.py --pack <pack-id> --target <workspace> --plan`
zeigt die geplanten Änderungen und SHA-256-Fingerabdrücke ohne Schreibzugriff.
Die Übernahme installiert keine Fremdsoftware und überschreibt vorhandene
Skills nicht. Nicht reguläre Dateien (einschließlich Symlinks) und
abweichende Bestandsdateien werden vor der Übernahme abgewiesen.
