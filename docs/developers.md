# Developer notes

Code map: [ARCHITECTURE.md](../ARCHITECTURE.md). Rules for changes: [CONTRIBUTING.md](../CONTRIBUTING.md) and [AGENTS.md](../AGENTS.md). Feature notes: [smart-dnd.md](smart-dnd.md), [tv-build.md](tv-build.md).

weeprayer is a small pure-Java Android app with no libraries.

## How reminders work

The month's table is stored on the phone. By default the app schedules its own alarms and notifications. Under Settings > Countdown Timer, "Clock app" (off by default) starts timers in the phone's Clock app instead; that needs "Display over other apps" so the timer can start from the background, and its sound is set in the Clock app.

## Data (Dubai)

The `times` workflow (on main) scrapes the Dubai table from Khaleej Times with `scripts/scrape.py` as the month turns and publishes it to the `data` branch as `dubai.txt`, a single commit replaced each time. The app reads `https://raw.githubusercontent.com/santarl/weeprayer/data/dubai.txt` (the repo must be public).

Order the app tries, once a month: the `data` branch; then Khaleej Times directly (only if the `kt` preference is on, it is off by default); then, if nothing is stored for the month, an offline calculation (default 10 minute iqamah). If none of those gives a table the app keeps the one it has.

First run: Actions > times > Run workflow. If the page layout changes the run fails and keeps the page as an artifact.

## Adirampattinam

Choose it under Location in Settings. The times are built into the app (`A.java`), copied from the town's printed timetable at Siddiq Palli (sheet dated 14-08-1972, worked out for 10.21N 79.25E in IST). The sheet lists five dates a month (1, 6, 12, 18, 24) and is the same every year; each date uses the latest row on or before it, and Luhr is 12:30 all year. The sheet has no Asr, so the earlier (Shafi'i) Asr is calculated from the sheet's noon. The 1 April Fajr was hidden behind prayer beads in the photo (4:4?) and is an estimate, 4:48. The iqamah defaults follow the local rule: 30 minutes after the azaan for Fajr, 20 for Luhr, Asr and Isha, 7 for Maghrib. Nothing is downloaded for this location.
