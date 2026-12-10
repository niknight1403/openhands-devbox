# AuraGrid / LaunchpadControl – Projektkontext

Zielrepository: niknight1403/LaunchpadControl. Bestehende Android-App (Expo 54, React Native, TypeScript, C++20/Oboe, JSI, USB-MIDI). Erhalte bestehende Module und Versionshistorie. Keine zweite App.

## Tatsächlicher Ausgangspunkt
README und docs/VERIFICATION_1.1.0.md dokumentieren Logik- und C++-Tests. Der aktuelle CI-Workflow baut keine native APK. README nennt eine stille Bridge ohne native Audioausgabe; diese ist kein Live-Audio-Nachweis. Android-Quellen enthalten Oboe, JSI, MIDI und Service, deren vollständige Gradle-Integration zu prüfen ist. Neun offene Issues #1–#9 betreffen Build, DSP, MIDI, Sequencer, Sync, KI, Design, QA, Release.

## Arbeitsbereiche
- App.tsx, src/engine/, src/midi/, src/components/, src/state/, src/recording/
- android/app/src/main/cpp/ und java/; docs/BUILD.md, docs/MIDI.md, docs/RELEASE.md
- Vorhandene Befehle: tools/ci/check.sh, npm run ci:types, npm run test:logic; vollständigen Expo-/Gradle-Build nach tatsächlicher Projektstruktur prüfen.
- Geschützte Pfade: .github/workflows/, Secrets, Signierschlüssel, .env; nur Vorschläge für Änderungen an diesen Pfaden im Statusbericht. Der äußere Workflow verwaltet Draft-PRs.
