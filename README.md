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

## Contributing

Pull requests go to the `staging` branch. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first: ask before any major change, keep changes additive and the commits tiny, and keep the app small. AI agents must follow [AGENTS.md](AGENTS.md).

Technical notes (how the data works, the builds, Adirampattinam's timetable) are in [docs/developers.md](docs/developers.md).
