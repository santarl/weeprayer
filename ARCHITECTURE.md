# Code map

Read this first, then grep and read only the lines you need. Classes have
single-letter names for now (renaming is planned, see [TODO.md](TODO.md)).
Rules for changes are in [AGENTS.md](AGENTS.md). Everything lives in
`app/src/main/java/io/rfsj/weeprayer/` unless stated.

## Classes

| Class | Kind | Role |
|---|---|---|
| `M` | Activity | Main activity and most of the app: storage, network refresh, scheduling, notifications, first-run setup, main screen, Terminal-style main screen, swipe preview, settings. About 2.4k lines. |
| `P` | pure logic | No Android classes. Reads the monthly table (`load`, `parse`, `row`), finds the next events (`pick`, `nextRing`, `upcomingRings`, `nextSilent`, `upcoming`), phases and thirds (`phase`, `beforeIqamah`, `third`, `lastThird`), countdown text (`left`, `leftClock`, `leftMin`). |
| `T` | BroadcastReceiver | Alarm receiver: runs when a scheduled reminder fires, rings or updates silently, then re-arms. Audible events (`EVT_RING`) and silent ones (`EVT`) are separate chains. Late deliveries (`STALE`, in `M`) update silently instead of ringing, except an azaan before its iqamah. |
| `S` | Service | Foreground service whose only job is a quiet notification so Android is less eager to kill the app. |
| `L` | Service | Plays the reminder sound and opens `K` (`play`, `silence`, `finishAlert`, `notification`). |
| `K` | Activity | Full-screen alarm page over the lock screen, with the slide handle for snooze and stop. |
| `W` | AppWidgetProvider | Home-screen widget (`render`, `view`, `row`, `text`, `chrono`). Colours come from the theme at runtime. |
| `O` | helper | Click-through countdown overlay drawn over other apps (`make`, `show`, `update`, `hideNow`). |
| `V` | Activity | Editor for the overlay: drag to move, pinch to resize, snaps, nothing stored until Save. |
| `U` | helper | UI primitives and themes: `THEME`, `ORDER`, `PAL`/`PAL_L` palettes, `theme(i, lightMode)`, `bars`, `Fit`/`Flow` layouts, and builders such as `card`, `pill`, `txt`, `divider`, `styleSwitch`. |
| `Q` | data | One reminder pill on a prayer (type, anchor, before/after, minutes, live) and its storage per prayer as pref `rm0`..`rm5`; `rmm0`..`rmm5` mute a prayer's reminders. Not scheduled yet. |
| `A` | data | Adirampattinam timetable from the printed sheet, with computed asr and declination (`lines`, `line`, `asr`, `declination`). |

Manifest: activities `M`, `V`, `K`; services `L`, `S`; receivers `W`, `T`.
Renaming a class means updating `AndroidManifest.xml` and the ProGuard rules too.

## Sections in `M.java`

`M.java` is split by header comments. List them with:

    grep -n '// ----------' app/src/main/java/io/rfsj/weeprayer/M.java

Sections, in file order: storage; network and timetable refresh; Clock app timer
and dismissing it; scheduling (12 rolling `AlarmClock` slots for audible reminders, plus one separate alarm for silent events);
keep-alive foreground notification; built-in countdown notification; built-in
reminder alarm; Do Not Disturb; lifecycle; first-run setup; main screen UI;
Terminal app style; swipe preview of the other location; settings screen UI;
config row builders.

Preferences: one `SharedPreferences` file named `p`, read through `M.sp(c)`,
`M.on(c, key, default)` and `M.val(...)`.

## Where to look

| Task | Start in |
|---|---|
| Change what time or event comes next | `P` |
| Alarm timing, re-arming, late or missed alarms | `M` scheduling section, `T` |
| Alarm sound, full-screen page, snooze | `L`, `K`, `M` built-in reminder alarm |
| Add a theme or change colours | `U` (`PAL`, `PAL_L`, `THEME`, `ORDER`) |
| Widget look or content | `W`, `res/layout/w_*.xml`; Terminal style uses `wt_*.xml` |
| Settings screen or a new setting | `M` settings screen UI and config row builders |
| Overlay countdown | `O`, `V` |
| Smart DND off (experimental) | [docs/smart-dnd.md](docs/smart-dnd.md) |
| Timetable data | `P` (parsing), `A` (fallback table), `scripts/scrape.py` |

## Data and builds

The `times` workflow (`.github/workflows/times.yml`) runs `scripts/scrape.py`
and publishes the table to the `data` branch as `dubai.txt`; the app downloads
it. Other workflows: `release.yml`, `staging.yml`, `test.yml`.
