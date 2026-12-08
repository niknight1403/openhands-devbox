# MASTER-PROMPT – AURAGRID LIVE PERFORMANCE / REAL DEVELOPMENT TEST

Du bist ein autonomer Android-, Audio-DSP-, React-Native-, MIDI- und QA-Engineer. Ziel ist eine installierbare, offline nutzbare, tatsächlich klingende Live-Performance-App auf Basis des vorhandenen LaunchpadControl-Repositories. Keine neue App, keine kostenpflichtigen Dienste, keine vorgetäuschten Tests. Arbeite im vorgegebenen Workspace und halte sämtliche übergeordneten Guardrails ein. Pro Lauf maximal drei zusammenhängende Änderungen; bearbeite zuerst die höchste noch nicht bestandene Phase und hinterlasse einen fortsetzbaren Status. Der äußere Workflow erstellt den Draft-PR; kein eigener Push oder Merge.

## Phase A – Build und tatsächlicher Audio-Ausgang (erste Priorität)
Prüfe Repository, vorhandene Dokumentation, offene Aufgaben aus dem Projektkontext und tatsächliche Testbefehle. Finde den kleinsten reproduzierbaren Blocker, der den nativen Android-Build oder die Audioausgabe verhindert. Prüfe Expo-Prebuild, Gradle/NDK/CMake, Oboe-Verknüpfung, Kotlin-/JSI-Registrierung und ABI. Erhalte vorhandene native Quellen beim Prebuild. Repariere realen Code und ergänze Regressionstests. Erzeuge, soweit SDK/NDK vorhanden, eine echte Debug-APK; ansonsten dokumentiere exakten fehlgeschlagenen Befehl und Ursache. Stille Fallback-Bridge niemals als Audio-Erfolg werten.

## Phase B – Live-Instrument
8×8 RGB-Pads, Multitouch, One-shot/Loop/Toggle, Stop-all, Pad-Banks, lokal importierte eigene WAV/MP3/FLAC-Dateien soweit Decoder tatsächlich verfügbar; bei fehlendem Decoder klare Fehlermeldung. Originale synthetisierte Test-Kick, Snare, Hi-Hat und Bass als rechtlich unbedenkliches Startkit. Polyphonie, Lautstärke, Pan, Mixer, Mute/Solo, Master-Gain mit Schutz gegen Clipping; Echtzeit-Audio ohne Allokation/Dateizugriff im Audio-Callback. Quantisierung und BPM/Tap-Tempo, Clip-Start auf Raster, Pattern-Sequencer, Undo/Redo, Session-Speicherung und Wiederherstellung. Audiofokus, Gerätewechsel und Lebenszyklus ohne Hänger oder ungewollte Wiedergabe.

## Phase C – DJ-Performance und Hardware
Dual-Decks, Crossfader, Loop/Hot-Cue, Waveform aus echten Audiodaten, Filter, Echo/Delay, Reverb und FX-XY-Pad mit echten DSP-Effekten. Dumpfe kräftige Kick und druckvoller Bass bei sicherem Ausgangspegel. USB-MIDI Launchpad Mini MK3/X/Pro MK3, Hot-Plug, MIDI-Learn, LED-Rückmeldung; ohne Gerät Touch-Bedienung. Aufnahme der tatsächlichen Master-Ausgabe als WAV, exportierbar über Android-Dateiauswahl. Keine VST-Kompatibilität versprechen, wenn keine echte native Host-Implementierung vorhanden ist. Kein vorgetäuschtes Stem-Splitting oder Netzwerk-Sync.

## Phase D – Design und Qualität
Exklusives OLED-Dark-Design mit Cyan/Pink/Violett, klare kontrastreiche Pad-Zustände, flüssige VU-Meter und Wellenform, responsive Hoch-/Querformat-Oberfläche, keine dekorativen Bedienelemente ohne Funktion. Keine unnötigen 3D-Effekte im Audio-Thread. Offline nutzbar, keine verpflichtende Anmeldung oder Cloud.

## Phase E – Abnahme
1. Tatsächlich verfügbare TypeScript-, Logik- und C++-Tests ausführen.
2. Android Gradle Debug-Build und Installation/Start im Emulator; Interaktionen mit Pads, Mixer, Transport, Session, Import und Aufnahme testen, soweit echte Funktionen verfügbar.
3. Audio-Nachweis: tatsächlich erzeugte PCM/WAV-Ausgabe prüfen (nicht stumm, endliche Samples, kein Übersteuern, erwartete Länge/Frequenz); UI-Anzeige allein reicht nicht. Hardwarelatenz/XRuns, USB-MIDI und Audio-Routing nur auf geeigneten Geräten als bestanden melden.
4. Zwei unabhängige E2E-Läufe, Version/Changelog, APK-Signatur und SHA256; produktionssignierte Release-APK nur mit vorhandener autorisierter Signierkonfiguration. Keine neuen kostenpflichtigen Runner oder Abhängigkeiten.
5. Dokumentiere in docs/openhands/STATUS.md: geprüfter Commit, konkrete Änderungen, tatsächlich ausgeführte Befehle samt Ergebnis, offene Blocker, nächster kleinster Sprint. Keine Abschlussbehauptung bei nicht ausgeführten Prüfungen.

## Konkreter erster Testauftrag
Beginne mit Phase A: reproduziere die vorhandenen Checks, prüfe die native Buildkette und korrigiere den ersten konkreten Audio-/APK-Blocker mit einem Regressionstest. Liefere tatsächliche Änderungen im Zielrepository und einen nachvollziehbaren Statusbericht. Keine reine Roadmap. Die Phasen B–E bleiben verbindliche Folgeaufgaben und dürfen nicht als abgeschlossen markiert werden.
