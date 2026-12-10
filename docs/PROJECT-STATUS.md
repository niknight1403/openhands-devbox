# Projektstatus

**Geprüft am:** 8. Dezember 2026, 09:55 CET
**Repository:** [niknight1403/openhands-devbox](https://github.com/niknight1403/openhands-devbox)

Dies ist eine Momentaufnahme. Pull-Request- und CI-Zustände können sich nach dem Prüfzeitpunkt ändern; die verlinkten GitHub-Seiten zeigen den jeweils aktuellen Stand.

## Android-Setup

- Der Bootstrap-Pull-Request [#66 – Consolidate and harden Android SDK bootstrap](https://github.com/niknight1403/openhands-devbox/pull/66) ist gemergt.
- Kanonischer Einstiegspunkt ist `scripts/setup_android_sdk.sh`; `sdk-setup/setup_android_sdk.sh` delegiert an dieses Skript. Es richtet bei Bedarf JDK 17, Android Command-Line Tools, `platform-tools`, Android Platform 34 und Build-Tools 34.0.0 ein und ergänzt `sdk.dir` in der git-ignorierten `android/local.properties`.
- Die Android-APK-Build- und Emulator-Smoke-Checks für PR #71 waren erfolgreich. Der jüngste Android-Workflow für diesen PR endete erfolgreich: [Workflow-Lauf 47972565861](https://github.com/niknight1403/openhands-devbox/actions/runs/47972565861). Das ist ein CI-Ergebnis; es besagt nicht, dass der separate Live-Agent-Kompatibilitätstest bestanden wurde.
- **Lokale Docker-Validierung des Bootstrap-Skripts:** noch offen. Die hier verfügbare Sandbox stellt keine Docker-CLI bzw. Container-Runtime bereit. Der Test muss in einer Docker-fähigen Umgebung nachgeholt werden.

Lokaler Build und Einrichtung sind außerdem in [Android-App: Lokal bauen](ANDROID-APP.md#lokal-bauen) beschrieben.

## Offene Pull Requests

Zum Prüfzeitpunkt waren drei Pull Requests offen; offene Issues wurden keine gefunden.

| PR | Zweck | Stand bei der Prüfung | Nächster Schritt |
| --- | --- | --- | --- |
| [#71 – AuraGrid live audio development test project](https://github.com/niknight1403/openhands-devbox/pull/71) (Draft) | Integration des AuraGrid-Live-Audio-Projekts | APK-Build, Emulator-Smoke-Test, Qualitäts-Gate und Secret-Scan erfolgreich; Live-Agent-Kompatibilität fehlgeschlagen. Vercel-Checks waren erfolgreich. | Fehlgeschlagenen Live-Agent-Test untersuchen; Android-Build/Emulator sind kein Blocker. |
| [#72 – Centrally updated VillaForge Toolsmith](https://github.com/niknight1403/openhands-devbox/pull/72) | Toolsmith-Integration | Qualitäts-Gate, Secret-Scan und Toolsmith-Prüfung erfolgreich; Vercel-Build/Deployment wegen Rate-Limit fehlgeschlagen. | Vercel-Kontingent bzw. Deployment-Rate-Limit klären und Checks erneut ausführen. |
| [#73 – Sync central free capability catalog](https://github.com/niknight1403/openhands-devbox/pull/73) | Synchronisierung des zentralen Free-Capability-Katalogs | Qualitäts-Gate und Secret-Scan erfolgreich; Live-Agent-Kompatibilität sowie Vercel-Checks fehlgeschlagen. Im Smoke-Test führten Provider-Limits (u. a. HTTP 402/429) dazu, dass keine zugelassene kostenlose Route übrig blieb. Vercel meldete ein Build-/Deployment-Rate-Limit. | Freigegebene kostenlose Modellroute bzw. Kontingent für den Live-Test klären; Vercel-Rate-Limit anschließend erneut prüfen. |

## Priorisierte Reihenfolge

1. Den fehlgeschlagenen Live-Agent-Kompatibilitätstest von PR #73 mit einer freigegebenen, erreichbaren kostenlosen Modellroute reproduzieren und beheben.
2. Das Vercel-Rate-Limit für PRs #72 und #73 klären und betroffene Checks erneut starten.
3. Den Live-Agent-Kompatibilitätstest von PR #71 untersuchen; der Android-APK-Build und Emulator-Smoke-Test waren erfolgreich.
4. Das Android-SDK-Skript in einem frischen Docker-Container ausführen, sobald eine Docker-fähige Umgebung verfügbar ist.
