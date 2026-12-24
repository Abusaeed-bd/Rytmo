# Rytmo

**Personal Health Intelligence — Understand Your Body. Smarter.**

Android app that reads data from the Kieslect BioKoop tracker (through Kstyle OS and Health Connect) and turns it into clear, explainable daily insights. English first, বাংলা second.

## Version 0.1
- Reads heart rate, HRV, SpO₂, sleep, steps and active calories from Health Connect (read only)
- Saves readings and daily summaries on the phone (no internet permission)
- Sleep detail, health monitor, load, trends, journal, hand-written logs and a rule-based coach
- Optional backup to the user's Google account or to a file, app lock and screenshot block
- Home screen with a draft Recovery score that shows how it was calculated
- Missing data is shown as missing, never as zero

Not a medical device. It does not diagnose anything.

## Get the APK
Open **Actions → Build APK → latest run → Artifacts → rytmo-debug-apk**.

The signing key is kept in the Actions cache, so a new build installs over the old one. If the cache expires (about a week without builds), uninstall the old build first; the history is re-read from Health Connect.

## Layout
- `domain/` — calculations, plain Kotlin with tests
- `app/` — Health Connect, database and screens

## Rules
No real health data, device logs or pairing codes in this repository.
