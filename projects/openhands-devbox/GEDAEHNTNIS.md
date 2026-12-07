# Projektgedächtnis: openhands-devbox

Dieses Gedächtnis gehört zum Projekt und wird von den Läufen selbst
fortgeschrieben. Der Workflow trägt jeden Lauf als Zeile unter "Läufe" ein;
alles andere ist bewusst knapp gehalten, damit es gelesen wird.

- **Wiederhole nicht**: was schon versucht wurde und nicht funktioniert hat.
- **Offene Punkte**: was ein Mensch entscheiden oder liefern muss.
- **Entscheidungen**: was gilt, damit es nicht erneut verhandelt wird.
- **Befunde**: belegte Erkenntnisse über das Zielprojekt.

## Läufe

- 2026-12-07 | Guardrail vergleicht auch Änderungen versionierter Dateien mit erkannten Credential-Werten aus Schutzdateien in `HEAD` und blockiert bei Treffer oder unvollständigem Scan den PR; lokale Änderungen bleiben bei Treffern in bestehenden Dateien erhalten. Grenzen: keine allgemeine Secret-Erkennung, unversionierte oder neue Zugangsdaten sind keine Scanquelle. Python-Suite: 237 Tests erfolgreich, einschließlich Workflow-Gate, Symlink-Fall und Git-Pfaden mit Platzhalterzeichen. Ein echter GitHub-Actions-Lauf wurde nicht gestartet.
- 2026-12-07 | Den Schutzdatei-Test unabhängig von globalen Git-Ignore-Regeln gemacht und Rücksetzung gelöschter Dateien sowie Erhalt ignorierter lokaler Dateien geprüft. Ursache war die nicht versionierte Testdatei, nicht ein nachgewiesener Fehler der Wiederherstellung. Python-Suite: 230 Tests erfolgreich; Android-Build nicht ausgeführt.
- 2026-12-07 | Lokalen Fähigkeitscheck für die Agentenlaufzeit ergänzt: Projektmarker, Lockfiles und PATH-Werkzeuge ohne Projektcode auszuführen; Leitprompt fordert Hashprüfung und isolierten Python-Start. Paketübernahme und gezielte Tests geprüft. Vollständige Python-Suite: 228 Tests, ein bereits bekannter Fehler `test_reverts_env_and_private_key_files`. Android-Build nicht ausgeführt; Java fehlt in dieser Laufzeit. Ein echter OpenHands-Lauf wurde nicht gestartet.
- 2026-11-23 | Agenten-Swarm-Zentrale mit Superagent-Phasen, Profilwahl, Autopilot-Status und manuellem Fähigkeitsscan ergänzt; Kompetenz-Wächter dokumentiert. `git diff --check` sauber. Python: 210 Tests, 1 unabhängiger Fehler in `test_reverts_env_and_private_key_files`; Android-Build mangels SDK nicht ausgeführt. Keine Workflow- oder Secret-Dateien geändert.
- 2026-11-17 | Profil angelegt; die vorhandene Android-Projektzentrale, Live-App-Ansicht und Free-Route-Hunter-Anbindung sind die Ausgangsbasis für die nächsten Sprints.
- 2026-11-17 | Lauf 44008918185 (failure) | Route `openai/gpt-oss-120b` | Branch `agent/app-devbox-sprint-1-20261117` | PR keiner | Dateien 0 | Ursache: keine nutzbare Modellroute nach Rate-Limits und veralteten Fallback-IDs. [Lauf](https://github.com/niknight1403/openhands-devbox/actions/runs/44008918185)
- 2026-11-17 | Lauf 44010545881 (failure) | Route openai/gpt-oss-120b | Branch agent/app-devbox-sprint-2-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44010545881]
- 2026-11-17 | Lauf 44012135916 (success) | Route openai/gpt-oss-120b | Branch agent/app-devbox-sprint-3-20261117 | PR https://github.com/niknight1403/openhands-devbox/pull/29 | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44012135916]
- 2026-11-17 | Lauf 44014703130 (failure) | Route openai/gpt-oss-120b | Branch agent/app-devbox-sprint-4-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44014703130]
- 2026-11-17 | Lauf 44016584859 (failure) | Route openai/gemini-3.1-flash-lite | Branch agent/app-devbox-sprint-5-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44016584859]
- 2026-11-17 | Lauf 44016845678 (failure) | Route openai/openai/gpt-oss-120b | Branch agent/app-devbox-sprint-6-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44016845678]
- 2026-11-17 | Lauf 44017237876 (failure) | Route openai/openai/gpt-oss-120b | Branch agent/app-devbox-sprint-7-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44017237876]
- 2026-11-17 | Lauf 44017679223 (failure) | Route openai/openai/gpt-oss-120b | Branch agent/app-devbox-sprint-8-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44017679223]
- 2026-11-17 | Lauf 44018000273 (failure) | Route openai/openai/gpt-oss-120b | Branch agent/app-devbox-sprint-9-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44018000273]
- 2026-11-17 | Lauf 44018396997 (failure) | Route openai/openai/gpt-oss-120b | Branch agent/app-devbox-sprint-10-20261117 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/44018396997]
- 2026-11-25 | Lauf 45541695758 (failure) | Route keine | Branch agent/app-auto10-202611250341-01 | PR keiner | Dateien 0 | Zugang OPENHANDS_GH_PAT [https://github.com/niknight1403/openhands-devbox/actions/runs/45541695758]

## Entscheidungen

- Jeder Sprint bearbeitet genau ein zusammenhängendes Verbesserungspaket.
- Änderungen an Workflows, Secrets und Repository-Einstellungen bleiben ausgeschlossen.
- Kostenlose Modellrouten werden vor dem Agentenlauf mit einem echten Mini-Aufruf geprüft; ausgefallene Routen werden für den aktuellen Lauf ausgeschlossen.

## Befunde

- Die Python-Testbasis umfasst nach Installation von PyYAML 196 erfolgreiche Tests.
- Ein Android-Build ist in der aktuellen Sandbox ohne Android-SDK nicht möglich.
- Provider-Modell-IDs ändern sich; Cerebras und Groq verwenden deshalb aktualisierte Fallbacks, eigene Listen können über `HUNTER_MODELS_<ANBIETER>` gesetzt werden.
- Lauf 44008918185 scheiterte im OpenHands-Superagenten an Provider-Rate-Limits beziehungsweise nicht mehr verfügbaren Modell-IDs, nicht an einem Devbox-Codefehler.

## Wiederhole nicht

- Nicht erneut behaupten, dass die Python-Tests wegen fehlendem PyYAML blockiert sind.
- Nicht erneut versuchen, den Android-Build ohne `ANDROID_HOME` oder `sdk.dir` zu starten.
- Nicht dieselben veralteten Cerebras- oder Groq-Modell-IDs als Fallback verwenden.

## Offene Punkte

- Die neue Route-Hunter-Version muss in den nächsten Sprintläufen verwendet und gegen die verfügbaren Repository-Secrets geprüft werden.
- Falls alle kostenlosen Provider kontingentbedingt ausfallen, muss ein Mensch Providerkontingent oder zusätzliche gültige kostenlose Routen bereitstellen.
- Nächster Code-Schritt: Android-SDK/CI-Build für Agenten-Swarm und `AutopilotStatusTest` nachholen.
- 2026-11-17 | Lauf 44010545881 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44010545881]
- 2026-11-17 | Lauf 44014703130 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44014703130]
- 2026-11-17 | Lauf 44016584859 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44016584859]
- 2026-11-17 | Lauf 44016845678 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44016845678]
- 2026-11-17 | Lauf 44017237876 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44017237876]
- 2026-11-17 | Lauf 44017679223 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44017679223]
- 2026-11-17 | Lauf 44018000273 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44018000273]
- 2026-11-17 | Lauf 44018396997 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/44018396997]
- 2026-11-25 | Lauf 45541695758 endete mit 'failure'; Ursache im Laufprotokoll prüfen, bevor derselbe Weg erneut versucht wird. [https://github.com/niknight1403/openhands-devbox/actions/runs/45541695758]
