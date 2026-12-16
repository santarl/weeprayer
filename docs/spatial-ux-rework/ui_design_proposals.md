# UI Design: Reorganizing Settings and Reminders

Status: final. Proposal 3, refined (see sections 4, 5 and 7).

## 1. Problem

Settings is a single long scroll with 14 collapsible sections, reached only via the gear on Home (see `ui_current.md`). About two thirds of its controls (roughly 40) are reminder-related:

- Reminder Sound, with per-prayer extras (5 prayers plus Last 1/3)
- Countdown Timer and Pre-Azaan Countdown + Overlay (overlapping)
- Iqamah settings, with 5 per-prayer minute rows
- Alarm Screen (snooze, auto-snooze)
- Auto Do Not Disturb (about 6 controls)

The rest is small: Location & Profile, Appearance, Display, Widget, Reliability & Background, Backup, Tools & Timetable.

Reminder control is also scattered. A long-press on a prayer's bell on Home opens a per-prayer offset overlay, so part of it already lives outside Settings.

Goals:
- Shrink Settings by moving reminder content out.
- Make reminders reachable without digging through Settings.
- Avoid hidden or conflicting gestures.

## 2. Current layout (reference)

```
┌────────────────────────────┐     ┌────────────────────┐
│  HOME (Your Location)   ⚙️ │◄───►│  FRIEND LOCATION   │
│  Dhuhr  02:31:44           │     │  London            │
│  Fajr / Dhuhr / Asr ...    │     │  (preview only)    │
└────────────────────────────┘     └────────────────────┘
        ⚙️ = only connection to Settings (14 sections, very long)
```

## 3. Proposals

All three share a base: Menu ◄► Home ◄► Friend Location, swiped horizontally. The Menu lists Reminders, Settings, Locations, Widget, Backup, Tools, About. They differ in how Reminders is reached.

### Proposal 1 (1A): separate screens via Menu only

Reminders and Settings are standalone screens opened by Menu buttons. No swipe access.

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│ MENU         │◄───►│ HOME         │◄───►│ FRIEND LOC.  │
│ • Reminders  │     │              │     │              │
│ • Settings   │     └──────────────┘     └──────────────┘
│ • Locations  │
│ • Widget ... │
└──────────────┘
REMINDERS: Azaan, Iqamah, Countdown, Alarm Behaviour
SETTINGS:  Location, Appearance, Display, Reliability,
           Widget, Backup, Tools
```

- Pros: no new gestures, simplest to build.
- Cons: Reminders take an extra tap or two. Settings duplicates Menu entries (Location, Widget, Backup, Tools).

### Proposal 2: Reminders above the Menu

Reminders sits above the Menu screen, reached by swiping up or down from it.

- Pros: keeps Home free of new gestures.
- Cons: hidden behind the Menu, so hard to discover. Settings is not drawn.

### Proposal 3: Reminders below Home

Reminders is reached by swiping up from Home.

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│ MENU         │◄───►│ HOME         │◄───►│ FRIEND LOC.  │
└──────────────┘     └──────┬───────┘     └──────────────┘
                            │ swipe up
                     ┌──────▼───────┐
                     │ REMINDERS    │
                     └──────────────┘
```

- Pros: fastest access, and it sits next to the bells it controls.
- Cons: adds a vertical gesture on Home. Settings is not drawn.

### Comparison

| | Reminders access | New gestures | Discoverability | Settings drawn |
|---|---|---|---|---|
| 1 | Menu, then tap | None | High (visible button) | Yes |
| 2 | Swipe from Menu | Vertical on Menu | Low | No |
| 3 | Swipe up from Home | Vertical on Home | Medium (see affordance below) | No |

## 4. Direction: Proposal 3, refined

Instead of a separate Reminders screen with four coarse entries, swiping up from Home expands the prayer table into its own screen, and reminders live inside it as pills.

### Expanded table: reminders as pills

Each prayer is a row (Fajr, Dhuhr, Asr, Maghrib, Isha, plus Last 1/3 of night) with a wrapping row of reminder pills and a **+** button. This replaces the repeated per-prayer rows (extras, iqamah minutes, before/at azaan, before/at iqamah) with one mechanism.

```
┌─────────────────────────────────────┐
│ REMINDERS                           │
│                                     │
│ Dhuhr                     12:17  🔔 │
│  (Notification 5 min before, live)  │
│  (Alarm at azaan) (Overlay 10 min   │
│  before)  (Notification 10 min      │
│  after iqamah)  [ + ]               │
│ ──────────────────────────────────  │
│ Asr ...                             │
│ Maghrib ...                         │
│ Isha ...                            │
│ Last 1/3 of night ...               │
│ ──────────────────────────────────  │
│ GLOBAL                              │
│ • Alarm sound   • Snooze            │
│ • Overlay position, count-up        │
│ • Auto Do Not Disturb               │
└─────────────────────────────────────┘
```

### Add-reminder flow

1. Tap **+** to open a dialog and choose a type: **Notification**, **Alarm** or **Overlay countdown**.
2. Pick the time with the existing circular picker: minutes of offset for Notification and Alarm, duration for Overlay countdown.
3. Notification only: toggle **Live countdown** (persistent until azaan). It is shown only for "before" reminders, since there is nothing to count down to otherwise.
4. Confirm. A pill is added, e.g. "Overlay 10 min before" or "Notification 5 min before, live".

Reminder types:

| Type | Behavior | Needs |
|---|---|---|
| Notification | Fires at the offset. Optional live countdown via the notification chronometer. | Notifications permission |
| Alarm | Rings at the offset, full-screen alarm page with snooze/stop. | Exact alarms, full-screen alarm |
| Overlay countdown | Floating countdown drawn over other apps for the given duration. | Display over other apps |
| Clock app timer (optional) | Starts a timer in the phone's Clock app. Shown only when enabled in Settings. | A Clock app |

If "Clock app timer" is enabled in Settings, a fourth type appears in the dialog (see decisions). This merges today's Countdown Timer, Pre-Azaan Countdown and Overlay groups into one concept, and the in-notification countdown becomes a toggle, not a separate reminder.

Details:
- **Anchors:** each pill is relative to azaan or iqamah, before or after, so iqamah reminders use the same flow.
- **Quick-add:** optional shortcut chips (e.g. "5 min before") to skip the three-step flow for common cases.
- **Delete/edit:** tap a pill to edit or delete inside the dialog, with an "x" on the pill.
- **Limits:** no cap on notification or alarm pills for now. At most 1 countdown pill per prayer (overlay or Clock-app timer), and only one timer of any kind active at a time. A prayer shows its last pill in full and a glyph with a count per type for the rest; tapping the row opens all its pills (wrapping), tapping elsewhere closes them. No scrolling inside a row. Block duplicate type and time on the same prayer.
- **Live countdown caveat:** the label should say "Live countdown" or "Persistent", not "non-dismissable". On Android 14 and later, users can swipe away most ongoing notifications. Remove it automatically at azaan.
- **Missing permissions:** if Overlay is chosen without "Display over other apps", the dialog explains and links to the setting.

### Data model and migration

Today each prayer has a few fixed fields. The new model is a list per prayer of (type, anchor, direction, minutes, live flag). On first run after the update, existing settings convert into pills automatically (reminder sound mode, minutes before, per-prayer extra, iqamah reminders, countdown notification, overlay lead time), so nobody loses their setup. The scheduler must handle a list of arbitrary length per prayer.

### Shared-element transition

The Dhuhr text on Home tweens into the Dhuhr header on the expanded screen, so the screen reads as the same table growing rather than a new page. The same applies to every row.

- Rows that exist on both screens (prayer name, time, bell) animate in place.
- New content (pills, add button, global section) fades in below.
- Reverse on swipe down.
- The motion makes the gesture self-explanatory. Add a small handle or chevron under the table as a static affordance too.

### Where current Settings content goes

| Current section | New home |
|---|---|
| Reminder Sound, per-prayer extras, Minutes before Azaan | Pills on each prayer (Notification/Alarm), alarm sound under Global |
| Iqamah (after azaan) | Pills anchored to iqamah; per-prayer iqamah minutes stay as the anchor setting |
| Countdown Timer (in-notification) | "Live countdown" toggle on Notification pills |
| Pre-Azaan Countdown + Overlay | Overlay countdown pills; position/size editor and count-up stay Global |
| Alarm Screen (snooze, auto-snooze) | Global |
| Auto Do Not Disturb | Global |
| Location & Profile | Menu: Locations |
| Appearance, Display | Settings |
| Reliability & Background | Settings (consider surfacing a warning on Home when a permission is missing) |
| Widget, Backup | Menu |
| Tools & Timetable (Pause, Test Reminder, Refresh) | Menu |

Settings would shrink to Appearance, Display and Reliability, so the ⚙️ on Home can stay as a shortcut or move into the Menu.

### Size

The app has no library dependencies and builds its views in code, and the swipe preview already uses framework animation APIs. The pill UI can reuse the `Flow` and `pill` builders and the circular picker. The shared-element transition needs no library. Replacing the repeated per-prayer rows with one loop should shrink the code, not grow it.

## 5. Decisions

| Question | Decision |
|---|---|
| Gear on Home | Keep for now as a Settings shortcut. |
| Swipe up on a friend location | Catch it with a toast: reminders are only supported for the current location for now. |
| Entry points to the expanded table | Swipe up from Home (only when the list cannot scroll), plus a Reminders entry in the left Menu as the fallback. |
| Global reminder settings | A separate screen, reached from the left Menu. |
| Bell icon | Stays. Tapping it is a quick toggle that disables all reminders for that prayer until it is tapped again (no automatic re-enable). Long-press scrolls to that prayer in the expanded list and highlights its row. |
| Clock-app timer | Stays a toggle in Settings. It no longer switches every timer to the Clock app. When enabled, it adds a "Clock app timer" option to the add-reminder dialog, and it counts as the prayer's one countdown. |
| Pill limits | No cap on notification and alarm pills for now. 1 countdown at most per prayer. Only one timer of any kind active at a time. |
| Overlapping timers | The running timer continues. The new timer is skipped, and a notification says it conflicted with the running one and was skipped. |
| Unlimited pills | Test the scheduler and pill row with large counts later, and revisit a cap if needed. |
| Muted prayer display | A crossed-bell glyph on both Home and the expanded table. Pills on a muted prayer look dimmed. |
| Polish | Low priority. First goal is the scaffold: working Menu and the expanded table screen. |
| Menu duplicates | Drop Widget, Backup and Tools from Settings later. |
| Migration | Verify after implementation. |

## 6. Deferred (low priority)

- Conflict notification wording, and whether to also warn at save time in the dialog.
- Testing the scheduler and pill row with large pill counts, and revisiting a cap.
- Migration check (see step 10; it must land before the old settings are removed).

## 7. Implementation plan

Atomic commits, in this order. The old Settings sections keep working until the final steps.

1. **Left Menu screen** (swipe from Home) with an entry linking to the current Settings screen.
2. **Expanded table, in place:** swipe up from Home grows the timetable (a pill area under each prayer, with the add button) until it fills the screen and Home scrolls to it; swipe down at the top or Back shrinks it. Only when the list cannot scroll, with the toast on friend locations. The left Menu gets a Reminders entry (the fallback) that opens Home with the table expanded. No separate screen. No behavior yet.
3. **(merged into step 2.)**
4. **Reminder data model and storage:** a list of reminders per prayer. No scheduling yet.
5. **Pill row component** (wrapping row, `Flow` and `pill`) rendering the stored list, with the crossed/dimmed muted style.
6. **Add/edit dialog:** type picker, circular picker, Live countdown toggle, delete. Tap a pill to edit, hold it to toggle.
7. **Home bell:** crossed-bell glyph, tap toggles all reminders for that prayer, long-press scrolls to and highlights that prayer in the Reminders screen. This replaces the old long-press overlay.
8. **Global reminder settings screen** and its Menu entry (snooze, alarm sound, overlay position, count-up, Auto DND, Clock-app timer toggle).
9. **Scheduling from pills,** one commit per type: Notification (plus Live countdown), Alarm, Overlay countdown, Clock-app timer, and the one-timer-at-a-time rule. Keep this behind a flag or hidden entry until step 10, so old settings and pills never schedule duplicates.
10. **Migration** of existing settings into pills.
11. **Remove the old Settings sections,** one section per commit. Then drop the Widget, Backup and Tools duplicates from Settings.
