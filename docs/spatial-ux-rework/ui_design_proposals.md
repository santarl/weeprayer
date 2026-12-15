# UI Design: Reorganizing Settings and Reminders

Status: draft. Leaning towards Proposal 3, refined (see section 4).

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

Instead of a separate Reminders screen with four coarse entries, swiping up from Home expands the prayer table into its own screen, and reminders live inside it.

### Expanded table

Each prayer becomes a richer row. Per-prayer controls that are currently repeated rows in Settings become columns or an inline expansion:

```
┌─────────────────────────────────────┐
│ REMINDERS                           │
│                                     │
│ Dhuhr                     12:17     │
│   Alert at azaan  [Off|Notif|Alarm] │
│   Minutes before  5    extra +0     │
│   Iqamah after    10                │
│   Bell            🔔                │
│ ──────────────────────────────────  │
│ Asr ...                             │
│ Maghrib ...                         │
│ Isha ...                            │
│ Last 1/3 of night ...               │
│ ──────────────────────────────────  │
│ GLOBAL                              │
│ • Alarm sound   • Snooze            │
│ • Countdown & overlay               │
│ • Auto Do Not Disturb               │
└─────────────────────────────────────┘
```

This replaces the five "X extra" rows and five "X iqamah" rows with one table.

### Shared-element transition

The Dhuhr text on Home tweens into the Dhuhr header on the expanded screen, so the screen reads as the same table growing rather than a new page. The same applies to every row.

- Rows that exist on both screens (prayer name, time, bell) animate in place.
- New content (per-prayer controls, global section) fades in below.
- Reverse on swipe down.
- The motion makes the gesture self-explanatory. Add a small handle or chevron under the table as a static affordance too.

### Where current Settings content goes

| Current section | New home |
|---|---|
| Reminder Sound, per-prayer extras | Expanded table (per prayer), alarm sound under Global |
| Minutes before Azaan | Expanded table |
| Iqamah (after azaan) | Expanded table (per prayer), countdown notification under Global |
| Countdown Timer, Pre-Azaan Countdown + Overlay | Global: merge into one "Countdown & overlay" group |
| Alarm Screen (snooze, auto-snooze) | Global |
| Auto Do Not Disturb | Global |
| Location & Profile | Menu: Locations |
| Appearance, Display | Settings |
| Reliability & Background | Settings (consider surfacing a warning on Home when a permission is missing) |
| Widget, Backup | Menu |
| Tools & Timetable (Pause, Test Reminder, Refresh) | Menu |

Settings would shrink to Appearance, Display and Reliability, so the ⚙️ on Home can stay as a shortcut or move into the Menu.

## 5. Open questions

1. **Gear on Home:** keep as a Settings shortcut, or remove?
2. **Friend locations:** friend previews leave settings unchanged. Should swipe up on a friend screen be disabled or read-only?
3. **Global reminder settings:** bottom of the expanded table (above) or a separate sub-screen?
4. **Gesture conflicts:** verify swipe up against list scrolling on small screens and with the widget.
5. **Bell long-press overlay:** keep it as a shortcut to the same per-prayer controls, or retire it?
6. **Table density:** does one expandable row per prayer stay readable with five prayers plus Last 1/3?
7. **Menu duplicates:** once Widget, Backup and Tools are only in the Menu, drop them from Settings (this was the main flaw in Proposal 1).

## 6. Next steps

- Confirm answers to the open questions.
- Wireframe the expanded table and the Global section.
- Prototype the shared-element transition to check it feels smooth.
- Draft the Settings and Menu screens that remain.
