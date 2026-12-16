## What and why

Spatial UX rework: reminders move out of Settings onto Home, driven by "pills" under each prayer.

**Navigation**
- Left Menu, reached by swiping right from the first location: Settings, Reminders, Widget, Backup, Tools. Widget, Backup and Tools are no longer in Settings; each has its own screen. The "Paused" banner opens Tools.
- Swipe up on Home expands the timetable in place (swipe down at the top or Back collapses it). Menu > Reminders opens it expanded.

**Reminders as pills**
- Each prayer has a list of pills: Notification, Alarm, Overlay or Clock timer (when its Settings toggle is on), before or after the azaan or iqamah, 0 to 60 min, optional live countdown. Add or edit in a two-step dialog; hold a pill to switch it off; "Copy from..." and a trash button per prayer.
- Rules: one Overlay and one Clock timer per direction per prayer; the last third has only its start.
- Scheduling now comes from the pills (`P.nextEvent`, `M.scheduleRing`, `M.scheduleSilent`, `T.pill`). Existing settings are converted into pills once on upgrade (`P.migrate`); a prayer that was off keeps its ringing pills, switched off.

**Home rows**
- Footer removed; rows and hero share the spare height. Reminder icons removed; the colour bar is hollow when nothing will remind.
- Tap a row to see its pills, tap a pill to open it in the table. Hold a row to mute its next occurrence (or open it when nothing is on).
- Pills slide in and unfold with the table animation.

**Removed (not additive)**
The old per-prayer reminder settings: Reminder Sound rows, Countdown notification, Screen overlay countdown, Count up and duration, Countdown lead time, Last 1/3 reminder, Iqamah countdown notification, Second timer to iqamah. Alarm sound, Snooze, Auto-snooze, overlay position and size, Auto DND and the Clock app toggle stay in Settings.

**Also in this PR**
- `tools/local-install.sh` and a debug build type (`.staging` id, "Prayer staging" label) for local builds.

**Known gaps**
- The count-up notification without the overlay is not carried over.
- The table height jumps when a prayer opens; expanding drops Fit's scale at once if Home was slightly too tall.

## Approval
- [ ] Agreed with the maintainer in issue #___

## Tested
Built and run on a device: [fill in]. Widget, Backup and Tools screens and the local script: [fill in]. Not run: [fill in].

## Size
[APK size before -> after]
