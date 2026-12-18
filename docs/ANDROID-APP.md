# Android-App: OpenHands Devbox

Die App ist die Steuerfläche für die Devbox. Eine Chat-Eingabe startet einen vollständigen
Entwicklungsdurchlauf im Zielprojekt: Planen, Implementieren, Prüfen, Draft-PR, optional
Merge und Folgedurchlauf.

## Was auf dem Gerät läuft und was nicht

Auf dem Handy laufen Oberfläche, Zustandsanzeige und die GitHub-Steuerung. Der Agent selbst
läuft **nicht** auf dem Gerät: OpenHands braucht Docker, einen großen Workspace und einen
Modellschlüssel. Diese Arbeit übernimmt der GitHub-Actions-Lauf in der Devbox.

Damit ist die Autonomie echt, aber indirekt: Die App startet und überwacht den Lauf und
entscheidet nur dort, wo es vorgesehen ist (Merge, Folgedurchlauf). Sie simuliert keine
Agentenschritte und zeigt ausschließlich Zustände, die GitHub tatsächlich meldet.

## Ablauf einer Chat-Eingabe

1. Die App sendet `task`, `profile`, `model`, `target` und `client_run` an den Workflow
   `openhands-task.yml` im Steuer-Repository.
2. Der Workflow legt den Branch `agent/app-<client_run>` im Zielprojekt an und startet die
   Rollen Architekt, Implementierer und Qualitätsprüfer.
3. Die App verwendet die beim Start zurückgegebene GitHub-Lauf-ID. Chat und Live-Workflow zeigen Status und Jobschritte etwa alle 15 Sekunden. Ohne ID wird kein fremder Lauf anhand der Uhrzeit zugeordnet.
4. Nach dem Lauf sucht die App den Draft-PR am Branch und zeigt ihn an.
5. Mit aktivem Schalter **Autonom** markiert die App den PR als bereit, wartet auf
   `mergeable` und führt einen squash-Merge aus.
6. Mit **Folgedurchläufen** startet danach ein weiterer Lauf, der das Ergebnis gegen die
   ursprüngliche Aufgabe prüft und Lücken schließt.

## Einrichtung

1. Fine-grained Token auf GitHub erstellen, Zugriff auf Steuer- und Zielprojekt:
   - Actions: read and write (Workflow starten, Status lesen)
   - Contents: read and write (Branch, Dateien)
   - Pull requests: read and write (PR, Merge)
2. APK installieren (Artefakt aus dem Workflow **Android APK** oder Release-Asset).
3. In den Einstellungen Token eintragen, Steuer-Repo (`niknight1403/openhands-devbox`),
   Workflow-Datei (`openhands-task.yml`) und Zielprojekt (`owner/repo`) prüfen.
4. **Token prüfen** antippen. Erst danach Aufträge senden.

Das Token liegt verschlüsselt auf dem Gerät (EncryptedSharedPreferences) und wird nicht
gespeichert, geloggt oder in Meldungen ausgegeben.

## Autonomiestufen

| Stufe | Verhalten |
| --- | --- |
| Standard | Agent liefert einen Draft-PR. Merge macht ein Mensch. |
| Autonom | Merge nach bestätigter Mergebarkeit, ohne Prüfung durch Menschen. |
| Autonom + Folgedurchläufe | Zusätzlich 1 bis 2 Prüf- und Nachbesserungsläufe. |

Autonomie endet dort, wo die Pipeline endet: Ein Lauf schreibt keine Workflows, keine Secrets
und pusht nie direkt auf `main`. Der Guardrail-Sanitizer setzt geschützte Pfade nach jedem Lauf
zurück.

## Grenzen, die die App nicht aufhebt

- Modellguthaben und Anbieterverfügbarkeit entscheiden über den Erfolg eines Laufs. Bleibt das
  Feld **Modell** leer, jagt der Free Route Hunter vor dem Lauf automatisch eine erreichbare
  kostenlose Route und prüft sie mit einem Mini-Aufruf; ohne erreichbare Route startet kein
  Agent. Ein eingetragenes Modell wird stattdessen zuerst geprüft.
- GitHub-Actions-Guthaben und Laufzeitlimits begrenzen die Länge eines Durchlaufs (90 Minuten).
- Ein Agent liefert selten beim ersten Lauf ein fertiges Produkt. Realistisch sind mehrere
  Durchläufe; die App macht sie nur bequem, nicht magisch.
- Ohne grüne Checks merged die App nicht. Das ist Absicht: Sie meldet die Blockade, statt sie
  zu umgehen.

## Lokal bauen

```bash
cd android
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Voraussetzungen: JDK 17, Android SDK (Platform 34, Build-Tools 34.0.0), Gradle-Wrapper ist
im Repository enthalten. Fehlt die Toolchain, richtet sie dieses Skript ein (idempotent,
auch in einer frischen Sandbox oder im Codespace):

```bash
bash scripts/setup_android_sdk.sh
```

Es installiert bei Bedarf JDK 17, die Android Command-Line-Tools, `platform-tools`,
`platforms;android-34` und `build-tools;34.0.0`. Die SDK-Lizenzen werden im Skript
nichtinteraktiv bestätigt; danach prüft das Skript `adb`, `android.jar`, `aapt` und
`apksigner`, bevor es erfolgreich endet.
Das Skript ergaenzt `sdk.dir` in der git-ignorierten `android/local.properties`, ohne andere
Eintraege zu ueberschreiben. Vorhandene SDK-Verzeichnisse und Befehle bleiben erhalten.
Globale Symlinks sind nur mit `ANDROID_SDK_LINK_GLOBAL=1` aktiviert.
`sdk-setup/setup_android_sdk.sh` delegiert an dasselbe Skript. Damit findet Gradle das SDK
auch ohne `ANDROID_HOME`. Ein Emulator-Smoke-Test braucht zusaetzlich `/dev/kvm` und laeuft
nur auf einem Host mit Virtualisierung (`scripts/android_emulator_smoke.sh`).

## Aufbau

```
android/app/src/main/java/dev/openhands/devbox/
  data/Settings.kt        Einstellungen, Token verschlüsselt gespeichert
  data/GitHubApi.kt       GitHub-REST: Dispatch, Runs, Steps, PR, Merge
  data/Models.kt          Antwortmodelle
  data/AutonomyEngine.kt  Ablaufsteuerung inklusive Warten und Merge-Entscheidung
  ui/ChatViewModel.kt     Zustand, Chatverlauf, Auftragsstart
  ui/ChatScreen.kt        Chat, Status, Profilwahl, Autonom-Schalter
  ui/SettingsScreen.kt    Einrichtung und Token-Prüfung
  ui/MainActivity.kt      Einstieg und Navigation
```

## Swarm-Deck, Projektanalyse und Anhänge

**Swarm** ist der Einstieg. Gehe zu **Dot-Chat → Projekt laden**. Die App lädt
GitHub-Metadaten und Root-Dateinamen; sie liest keine Dateiinhalte und startet bei
der Analyse keinen Workflow. Verbesserungsvorschläge, Entwicklungsschritte und
Projektideen sind Entwürfe. Wähle **In Entwurf übernehmen**, bearbeite den Text
und sende ihn bewusst. Nur freigegebene Ziel-Repositories können Entwicklung
starten. Der Reiter **Workflow** zeigt die Jobs und Schritte des exakt zugeordneten
Laufs und öffnet GitHub-Logs und Artefakte. Die App steuert nicht den laufenden
Agenten interaktiv; neue Chat-Aufträge werden separat übermittelt.

Über **Datei** wählst du Fotos, Videos und unterstützte Dokumente. Die Auswahl
bleibt lokal, bis du dem öffentlichen Upload ins angezeigte Repository zustimmst.
Die Dateien werden auf einem separaten `dot-attachments-…`-Zweig bereitgestellt,
nicht auf `main`. Der bestehende GitHub-Runner erhält commit-genaue Rohadressen.
Aufträge mit Anhängen bleiben beim Draft-PR; kein automatischer Merge oder
Folgelauf. Der Ablagezweig bleibt in GitHub sichtbar, auch wenn ein Upload nur
teilweise gelingt. Keine vertraulichen Dateien auswählen. Private Repos
unterstützen mit diesem Transport keinen Datei-Upload.

Höchstens fünf Dateien, 20 MB je Datei und 40 MB insgesamt. Verdächtige Typen
und typische Secret-Dateinamen werden vor dem Lesen blockiert. Das ist keine
Prüfung der Dateiinhalte. Abbrechen im Bestätigungsdialog lädt nichts hoch.
