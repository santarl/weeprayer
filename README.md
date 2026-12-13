# weeprayer

A small, free Android app that reminds you of prayer times. It shows the day's times, counts down to the next prayer, and can ring a reminder, silence your phone around prayers, and show a widget on your home screen. No ads, no accounts.

| | Version | Get it |
|---|---|---|
| **Release** (recommended) | [![release](https://img.shields.io/github/v/release/santarl/weeprayer?label=release)](https://github.com/santarl/weeprayer/releases/latest) | [Download the latest release](https://github.com/santarl/weeprayer/releases/latest) |
| **Staging** (newest features, may have bugs) | [![staging](https://img.shields.io/github/v/release/santarl/weeprayer?include_prereleases&filter=staging-*&label=staging)](https://github.com/santarl/weeprayer/releases?q=staging) | [See the latest staging builds](https://github.com/santarl/weeprayer/releases?q=staging) |

## Install

1. Open one of the links above on your Android phone and download the file ending in `.apk` (under "Assets").
2. Open it. If Android asks, allow installing from your browser or files app once.
3. Staging installs next to the release version as "Prayer staging", so you can try it without losing the release app.

## What it does

- **Prayer times** for **Dubai** (the monthly table is downloaded) and **Adirampattinam** (built into the app). Pick your place under Location in Settings.
- **Countdown** to the next prayer on the main screen, as a notification, and optionally as a small overlay over other apps.
- **Reminders** before the azaan and before the iqamah, with an alarm screen you can snooze or stop.
- **Iqamah times** you can change per prayer, and the **last third of the night** for tahajjud.
- **Do Not Disturb** that switches on before each prayer and off after it. An experimental **Smart DND off** can end it early once you have walked out of the masjid; it learns from you first.
- **Home-screen widget** that works at many sizes, down to a tiny countdown.
- **Themes** (dark, light, and more), 12 or 24-hour time, and **Backup**: export or import your settings as a file or by copy and paste.

## First time

Open the app and follow the prompts: allow notifications, then remove the battery restriction so Android does not stop your reminders. Some phone brands also need "auto-start" switched on; the app tells you when yours does. You can try a test reminder from Settings.

## Privacy

The app has no accounts, asks for no location, and only downloads the monthly Dubai timetable. Smart DND, if you turn it on, uses the step counter and the "Physical activity" permission, nothing else.

## Help and ideas

Found a wrong time or a bug, or have an idea? Open an issue on this page. Suggestions are welcome.

## Licence

GPL-3.0. Free to use, share and change.

---

# For developers

Tiny Dubai prayer-time reminder. Pure Java, no libraries. Once a month it reads the Dubai table from Khaleej Times, then starts Clock-app timers: 20 minutes before each prayer (labelled with its name) and 10 minutes from each azaan. Timer sound is set in the Clock app (set it to silent/vibrate there).

One-time setup: open the app, allow "display over other apps" (lets it start the Clock timer from the background), then use "test timer" and go to the home screen.

Build: Actions -> "test build" (side-by-side APK) or "release". Needs the secrets KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS.

## Data

The `times` workflow (main) scrapes the Dubai table with `scripts/scrape.py` as the month turns and publishes it to the `data` branch as a single commit, replaced each time. The app reads `https://raw.githubusercontent.com/santarl/weeprayer/data/dubai.txt` (the repo must be public). First run: Actions -> times -> Run workflow. If the page layout changes the run fails and keeps the page as an artifact.

## Adirampattinam

Choose it under Location in config. The times are built into the app (`A.java`), copied from the town's printed timetable at Siddiq Palli (sheet dated 14-08-1972, worked out for 10.21N 79.25E in IST). The sheet lists five dates a month (1, 6, 12, 18, 24) and is the same every year; each date uses the latest row on or before it, and Luhr is 12:30 all year. The sheet has no Asr, so the earlier (Shafi'i) Asr is calculated from the sheet's noon. The 1 April Fajr was hidden behind prayer beads in the photo (4:4?) and is an estimate, 4:48. The iqamah defaults follow the local rule: 30 minutes after the azaan for Fajr, 20 for Luhr, Asr and Isha, 7 for Maghrib. Nothing is downloaded for this location.

## Contributing

Pull requests go to the `staging` branch. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first: ask before any major change, keep changes additive and the commits tiny, and keep the app small. AI agents must follow [AGENTS.md](AGENTS.md).
