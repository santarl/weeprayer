# Developer notes

Code map: [ARCHITECTURE.md](../ARCHITECTURE.md). Rules for changes: [CONTRIBUTING.md](../CONTRIBUTING.md) and [AGENTS.md](../AGENTS.md). Feature notes: [smart-dnd.md](smart-dnd.md), [tv-build.md](tv-build.md).

weeprayer is a small pure-Java Android app with no libraries.

## How reminders work

The month's table is stored on the phone. What happens around a prayer is a list of reminders (pills) per prayer, added on the main screen (swipe up for the timetable, tap + on a prayer). Each has a type (Notification, Alarm, Overlay, Clock timer), counts from the azaan or the iqamah, and is some minutes before or after it. An Alarm rings, a Notification sounds once or, when live, is the countdown notification, an Overlay draws the countdown (or, after the prayer, the count-up) over other apps, and a Clock timer starts a timer in the phone's Clock app. Under Settings > Countdown Timer, "Clock app" (off by default) offers the Clock timer type; that needs "Display over other apps" so the timer can start from the background, and its sound is set in the Clock app. Alarm sound, snooze and auto-snooze, the overlay's position and size, Do Not Disturb and the iqamah times stay in Settings.

In code: `Q` stores the pills (prefs `rm0`..`rm5`), `M.pills` hands them to `P.nextEvent`, which finds the next event (pure Java: where each pill starts and ends from its anchor, time and direction). Alarm pills are armed on a rolling set of AlarmClock slots (`M.scheduleRing`), everything else, Do Not Disturb and the daily refresh one event at a time (`M.scheduleSilent`). The event travels in the intent (extra `ev`), and `T.pill` does what it says. Event keys are time << 16 | slot, where the slot is pill index * 6 + prayer (so there is no practical limit on pills a prayer; `P.PILL_MAX` only guards the slot arithmetic), with Do Not Disturb and the daily refresh above them. The cursors are prefs `rk2` and `sk2`. The first time the pills drive the reminders `M.migrate` turns the old per-prayer settings into pills (`P.migrate`, flag `rmv`).

## Data (Dubai)

The `times` workflow (on main) scrapes the Dubai table from Khaleej Times with `scripts/scrape.py` as the month turns and publishes it to the `data` branch as `dubai.txt`, a single commit replaced each time. The app reads `https://raw.githubusercontent.com/santarl/weeprayer/data/dubai.txt` (the repo must be public).

Order the app tries, once a month: the `data` branch; then Khaleej Times directly (only if the `kt` preference is on, it is off by default); then, if nothing is stored for the month, an offline calculation (default 10 minute iqamah). If none of those gives a table the app keeps the one it has.

First run: Actions > times > Run workflow. If the page layout changes the run fails and keeps the page as an artifact.

## Adirampattinam

Choose it under Location in Settings. The times are built into the app (`A.java`), copied from the town's printed timetable at Siddiq Palli (sheet dated 14-08-1972, worked out for 10.21N 79.25E in IST). The sheet lists five dates a month (1, 6, 12, 18, 24) and is the same every year; each date uses the latest row on or before it, and Luhr is 12:30 all year. The sheet has no Asr, so the earlier (Shafi'i) Asr is calculated from the sheet's noon. The 1 April Fajr was hidden behind prayer beads in the photo (4:4?) and is an estimate, 4:48. The iqamah defaults follow the local rule: 30 minutes after the azaan for Fajr, 20 for Luhr, Asr and Isha, 7 for Maghrib. Nothing is downloaded for this location.
