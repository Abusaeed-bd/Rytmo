# Rytmo

**Personal Health Intelligence — Understand Your Body. Smarter.**

Android app that reads data from the Kieslect BioKoop tracker (through Kstyle OS and Health Connect) and turns it into clear, explainable daily insights. English first, বাংলা second.

## Version 0.1
- Reads heart rate, HRV, resting HR, SpO₂, sleep, steps and active calories from Health Connect (read only)
- Saves daily summaries on the phone (no internet permission)
- Home screen with a draft Recovery score that shows how it was calculated
- Missing data is shown as missing, never as zero

Not a medical device. It does not diagnose anything.

## Get the APK
Open **Actions → Build APK → latest run → Artifacts → rytmo-debug-apk**.

Debug builds from GitHub are signed with a new key each time, so uninstall the old build before installing a new one. The history is re-read from Health Connect.

## Layout
- `domain/` — calculations, plain Kotlin with tests
- `app/` — Health Connect, database and screens

## Rules
No real health data, device logs or pairing codes in this repository.
