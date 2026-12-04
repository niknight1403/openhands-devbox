# Sprints 1–10

Kurze Übersicht der zehn abgeschlossenen Sprints (Quelle: `.openhands-plan.md`).

| # | Sprint | Kern |
|---|---|---|
| 1 | Routen-/Autopilot-Status lesbar | Reiner Text-Formatter: best route, latency, tools_ok, Datum |
| 2 | Projekt-Gedächtnis-Ansicht | Leere/große Gedächtnis-Texte kürzen, Status ehrlich |
| 3 | Tool-Packs-Inventar | plugin-packs.json-Struktur als Datenmodell + Anzeige (nur Katalog, kein Install) |
| 4 | Laufverlauf mit Links | createdAt lokal formatieren, htmlUrl nur bei http(s), Status-Mapping zentral |
| 5 | Barrierefreiheit | contentDescription/semantics, 48dp-Ziele, Labels |
| 6 | Dashboard-Status | Design-Name + letzter Lauf-Status statt nur busy/profil |
| 7 | Chat-Fehlerzustände | Leerzustand, Wiederholen-Hinweis bei Fehler, keine toten Buttons |
| 8 | Einstellungs-Validierung | URL-/Repo-Fehlertexte als reine Funktion + Anzeige, Tests |
| 9 | Live-Vorschau laden/Fehler | Ladebalken, Fehlertext, Neu-Laden nur wenn gültig, kein JS-Default-Wechsel |
| 10 | Sprintbericht-Skript | Markdown-Bericht aus git-Status/Diff-Stat, ohne Secrets (`scripts/sprintbericht.py`) |

Hinweis: Sprint 11 ist offen.

---

# Sprints 11–20

| # | Sprint | Kern |
|---|---|---|
| 11 | Fehlermeldung beim Speichern | `Settings.fehlermeldung()` wird in Settings angezeigt, kein stiller Abbruch |
| 12 | Chat-Statusdetails | Lauf-Button nur bei gültigem http(s)-Link (`RunText.linkGueltig`) |
| 13 | Dashboard-Navigation | Zähler „5 Designs verfügbar" in der KERNMODULE-Überschrift |
| 14 | Design-Vorschau | Anzahl der Designs in der Settings-Überschrift (`DesignThemes.alle.size`) |
| 15 | Autopilot-Warnungen | `RouteStatusText.warnText` eingebunden (max. 3 + Rest) |
| 16 | Run-Links öffnen | „Link öffnen" klickbar nur bei http(s) via `LocalUriHandler` |
| 17 | Projekt-Hub Routen | Routen-Status als zusätzliche Zeile in der Free-Route-Hunter-Card |
| 18 | Fehlertexte-Tests | Alle Zweige von `fehlermeldung` abgedeckt (Token, Owner, Theme, Iterations, Fallback) |
| 19 | Bericht erweitert | Zähler: Dateien, untracked, Sprint-Dateien in `sprintbericht.py` |
| 20 | Sprintdoku 11–20 | Diese Tabelle; Hinweis Sprint 21 offen |

## Sprints 21–30: Stabilisierung

| # | Änderung |
|---|---|
| 21 | Doppelte Companion-Deklaration in Settings zusammengeführt. |
| 22 | Theme-Normalisierung beim Laden und Speichern eindeutig referenziert. |
| 23 | Fehlenden Import für die Dashboard-Rollensemantik ergänzt. |
| 24 | Weblinks anhand von Schema, Host und Benutzerinfo validiert. |
| 25 | Dieselbe Validierung für Lauf- und Nachrichtenlinks im Chat verwendet. |
| 26 | Validierte Links im Agenten-Swarm als beschriftete Buttons dargestellt. |
| 27 | Dashboard-Anzahl aus dem Designkatalog abgeleitet. |
| 28 | Doppelte Routenstatusanzeige im Projekt-Hub entfernt. |
| 29 | Sprintbericht zählt einzelne unversionierte Dateien und berücksichtigt Änderungen im Index; Zähler getestet. |
| 30 | Sprintstand und Prüfgrenzen dokumentiert. |

Die Python-Tests des Sprintberichts wurden ausgeführt. Die Android-Prüfung
konnte mangels Java nicht starten; die Kotlin-Änderungen sind nicht als
kompiliert oder auf einem Gerät geprüft freigegeben.

## Sprints 31–40: Verlässlicher Sprintbericht

| # | Änderung |
|---|---|
| 31 | Git-Status mit NUL-getrennten Pfaden lesen. |
| 32 | Git-Ausgabe ohne Zeilenumbruch-Normalisierung dekodieren. |
| 33 | Ziel- und Quellpfade von Umbenennungen getrennt auswerten. |
| 34 | Unversionierte Dateien anhand ihres Statuscodes zählen. |
| 35 | Pfade mit Steuerzeichen einzeilig darstellen. |
| 36 | Vorgemerkte Änderungen auch ohne ersten Commit ausweisen. |
| 37 | Bei fehlendem Git-Status unbekannte statt null Dateien melden. |
| 38 | Markdown-Codeblöcke passend zur Git-Ausgabe begrenzen. |
| 39 | Sonderfälle mit Regressionstests und einem lokalen Test-Repository prüfen. |
| 40 | Verhalten und Prüfbereich dokumentieren. |

Der Bericht enthält Dateinamen und Änderungszahlen, aber keine Dateiinhalte.
Die Statistik vergleicht den Arbeitsstand mit HEAD (oder einem leeren Baum).
Unversionierte Dateien erscheinen im Status und im Zähler, nicht im Diff-Stat.

## Sprints 41–50: Chat & Einstellungen stabilisieren

| # | Sprint | Kern |
|---|---|---|
| 41 | Einstellungen speichern mit Rückmeldung | `updateSettings` gibt Erfolg zurück, Bestätigung im Screen |
| 42 | Live-Validierung in Einstellungen | Fehlermeldung schon bei Eingabe, nicht erst beim Speichern |
| 43 | Anhänge leeren | Button entfernt alle angehängten Dateien |
| 44 | Iterations-Info im Lauf | Bereits vorhanden (Event.Info „Durchlauf X von Y") |
| 45 | Status-Zeitstempel im Chat | Zeitstempel bei Statuswechsel und in der Titelzeile |
| 46 | Verbindungstest-Status | Test-Ergebnis in OK-/Fehler-Farbe direkt angezeigt |
| 47 | Letzte-Lauf-Kachel | Bereits vorhanden (Dashboard, über RunText) |
| 48 | Projekt sofort speichern | Projektwahl speichert Settings direkt (bereits implementiert) |
| 49 | Erneut versuchen nach Fehler | Button startet den Lauf mit dem aktuellen Entwurf erneut |
| 50 | Dokumentation 41–50 | Diese Tabelle; Hinweis Sprint 51 offen |

Hinweis: Sprint 51 ist offen.

## Sprints 51–60: Android-Stabilität & Live-Vorschau

| # | Sprint | Kern |
|---|---|---|
| 51 | Kotlin-Fixes absichern | SettingsScreen/MainActivity/ChatViewModel Verdrahtung fix |
| 52 | Kotlin-Sanitycheck | `scripts/kotlin_sanity.py` ohne JDK/Gradle |
| 53 | CI-Prüfung | Vorbestehende yaml-Fehler unverändert; APK-Build bleibt CI-offen |
| 54 | Live-Vorschau Projekt-Kontext | Projektwechsel reflektiert sofort; Back führt zu Chat |
| 55 | Multi-Design & Viewport | Theme-Name in Titel; Umschalter Mobil/Kompakt |
| 56 | Lade-/Fehler-UX | Status-Badges „Lädt…"/„Fehler", „Erneut laden"-Button |
| 57 | Chat-Rückkopplung | „An Chat übergeben" bei Fehler; `sharePreviewStatus` im ViewModel |
| 58 | — | Reserviert für CI-Fix/Bestätigung |
| 59 | — | Reserviert |
| 60 | Dokumentation 51–60 | Diese Tabelle; Hinweis Sprint 61 offen |

Hinweis: Sprint 61 ist offen.
