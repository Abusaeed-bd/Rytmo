# Abeat Insight

(Formerly Rytmo. The package id, database and backup format keep the old name so updates keep the saved data.)

**Personal Health Intelligence — Understand Your Body. Smarter.**

Android app that reads data from the Kieslect BioKoop tracker (through Kstyle OS and Health Connect) and turns it into clear, explainable daily insights. English first, বাংলা second.

## Version 0.1
- Reads heart rate, HRV, SpO₂, sleep, steps and active calories from Health Connect (read only)
- Saves readings and daily summaries on the phone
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

## Profile and Google sign-in

Settings (the circle at the top right) holds the profile, units, theme, language, start of the week,
backup and privacy. Google sign-in is optional. To switch it on:

1. In Google Cloud, create an **Android** OAuth client (package `com.abusaeed.rytmo`, plus the SHA-1 of the
   signing key, which the build log prints) and a **Web application** OAuth client.
2. Put the web client ID in `google_web_client_id` in `app/src/main/res/values/strings.xml`.
   A client ID is public. Never commit a keystore or a client secret.

Keep the signing key in the `DEBUG_KEYSTORE_B64` repository secret, or sign-in stops working when the
cached key expires.

## Home screen and profile photo (0.7)

The Today screen has an animated recovery ring, one card per number and a floating tab bar.
Fonts: Outfit and Plus Jakarta Sans (SIL Open Font License, texts in `app/src/main/assets/licenses`).
Animations follow the phone's animation-speed setting.

A profile photo is picked with Android's photo picker (no storage permission) and a small copy is kept
inside the app. It is part of the Google account backup when that is on, but not of the backup file.
"Delete all Rytmo data" removes it.

## Colours and charts (0.8)

Ocean navy at night, white by day. Each colour means one thing (see `ui/Theme.kt`): green, amber and
red are only for status; violet is sleep, pink heart rate, magenta HRV, turquoise oxygen and water,
orange movement. Sleep, Body, Activity and Insights are laid out as cards with animated charts.

## Reading the band directly (0.9, experimental)

Settings → BioKoop band. Rytmo opens a second, listening line to the band while Kstyle OS stays
connected, and sends only four read requests (battery, sleep, minute values, stress), the same ones
Kstyle sends when it syncs. It never pairs, sets the clock or changes a setting. The decoding
(`domain/.../Biokoop.kt`) was matched against what Kstyle showed for the same moments; tests use
made-up packets only. What it reads is merged with Kstyle's Health Connect data: same minute, one
reading; overlapping sleep, the longer record.

Never commit Bluetooth logs: they hold the pairing code and personal readings.

## Glass design and weather (0.14)

Deep green with glass cards and a painted leaf backdrop (`ui/Glass.kt`); Lora for headings
(SIL Open Font License, in `app/src/main/assets/licenses`).

Weather is off until the person switches it on. It is the only use of the internet by the app
itself: a position rounded to one decimal, or a typed city name, goes to
[Open-Meteo](https://open-meteo.com) (free for non-commercial use, data CC BY 4.0). No health data is
sent. A paid app would need Open-Meteo's commercial plan.

## Looking back and ahead (0.15)

Insights has three parts. All of it is worked out on the phone (`domain/.../Review.kt`, tested):
month and three-month comparisons; tomorrow's Recovery for different sleep lengths; usual ranges and
what Recovery tends to follow; body clock; a seven-day stress map from the band; one self-experiment
at a time, judged against the two weeks before; a one-page PDF of the last 30 days.

## Breathing and fitness (0.16)

Activity has a paced breathing exercise (live heart rate from the band when connected) and a rough
VO₂max estimate from age and sleeping heart rate. Neither needs a new permission.

## Colours (0.17)

Settings > Display > Colour: Forest, Ocean, Plum, Sunset, Rose or Graphite, each with a dark and a
light form. The colour table is `ui/Accents.kt`; colours that carry a meaning do not change.

## Icons (0.18)

`ui/Icons.kt` holds every icon as layers on a 24 by 24 grid, each with its own motion; `ui/ArtIcon.kt`
draws them. In the tab bar only the chosen icon moves, settings icons draw in once, and nothing moves
when the phone has animations turned off.

## Touching the charts (0.19)

A tap, or a finger drawn sideways, on any chart says what is there and when: the sleep stage with its
length and times, the reading nearest that moment, the hour's steps or heart rate, a day's value, or a
cell of the stress map. A stretch with no reading says so; nothing is filled in.
