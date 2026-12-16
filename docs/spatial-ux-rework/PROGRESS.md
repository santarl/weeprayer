# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu is a panel left of Home: both directions follow the finger and slide on with `glide`.
- Menu is a panel about 45% wide (`panelW()`), with Home still visible (dimmed) beside it. Tap Home, or swipe left, closes it.

- Step 2 (replaces the earlier separate-screen steps 2, 3 and 3b, which were dropped): swipe up on Home expands the timetable in place. A pill area under each prayer (see the pills note below), Home scrolls so the table is at the top, the hero and header are out of view. Swipe down at the top, or Back, collapses it. Menu has a "Reminders" entry that opens Home with the table expanded. Step 3 of the plan is merged into this.

- Step 4: reminder data model and storage, no scheduling: class `Q` (new file `Q.java`): `Q.get(ctx, k)`, `Q.put(ctx, k, list)`, `Q.muted(ctx, k)`; prefs `rm0`..`rm5` (one string per prayer, 5 is the last third) and `rmm0`..`rmm5` (mute flag). Backup picks them up on its own (it copies all prefs). Nothing reads them yet.

- Step 5: the pills are drawn from the stored list: `fillPills(flow, k)` (just above `at`) puts one pill per `Q` (its `label()`), dimmed to 45% while `Q.muted`, then the "+" at the end. Called once when Home is built; there is no UI to add pills yet.

- Step 6: add/edit dialog `remDlg(k, idx)` (idx -1 adds), opened by the "+" pill or by tapping a pill. Chips for type (Notification, Alarm, Overlay, and Clock timer only when the Settings toggle `tmr` is on), Before/After, Azaan/Iqamah, the round dial (`U.Dial`, 0-60 min, 0 reads "at"), Live countdown (Notification before the prayer only), Delete. Holding a pill switches just that pill off or on (new `off` field in `Q`, stored as a sixth value; entries without it read as on). Blocked on save: same type, anchor and time as another pill ("Already added"), and a second countdown (Overlay or Clock timer) on a prayer.

- Step 7 (superseded: the Home bells were later removed, see below): Home bell. Tap still flips the old per-prayer reminder setting (the old system, unchanged) and now also sets `Q` mute for that prayer (`muteQ(k, mute)`, pref `rmm<k>`), so the pills dim with it. The crossed-bell glyph was already there (`paintBells`), and the expanded table shows the same bell views. Long press (was the old extra-offset dial, `azoDial`, now unused on Home but still in Settings terms) calls `focusRow(k)`: opens the table if it is closed, scrolls to that prayer and lights its row for 1.5 s (`hl`/`hlUntil` for the five prayers, read by `draw()`; a timed background for the last third).

After step 7, asked for by the maintainer:
- Home footer removed. `stretchHome(spare)` (hook `U.Fit.stretch`) shares spare screen height between the table rows (about 3/4) and the hero card.
- Home bells removed (tap to mute, hold to focus). Times sit at the right edge; `rowGlyphs[k]` shows one glyph per reminder type on each row.
- Outlines from `U.round` are 1dp, not 1px.
- Closed pill areas show glyphs only. The row glyphs travel into the pill area as the table expands (`moveGlyphs`).
- Pill area order: pills or glyphs, then "Copy from..." (no reminders) or trash (has some, asks first), then a filled "+", always last. "Copy from..." shows only when another prayer has reminders.
- The reminder dialog has two steps: type, then timing. Editing opens on the timing.
- Home row glyphs are bare: icon only, no outline, fill or count, packed 6dp apart (`paintRowGlyphs`: background alpha 0, negative side margins). `moveGlyphs` fades each one's pill in with the expansion progress while it travels to its place; the pill with the count takes over at the end (a count of 2 or more makes it a little wider, so it shows as a small step then).

Retiring the old reminders, asked for by the maintainer:
- Step 8 dropped: the global options (alarm sound, snooze, auto-snooze, overlay position and size, Auto DND, the Clock app toggle) were already in Settings, so there is no second screen.
- Dialog rules changed to suit the old behaviour: one Overlay and one Clock timer in each direction (before, after) per prayer; Overlay and Clock timer need minutes ("Set the minutes"); no limit on pills a prayer beyond those rules and "Already added"; the last third hides Azaan/Iqamah and says "start".
- Step 9 (the pills drive the reminders): `P.nextEvent` / `P.upcomingEvents` (pure, run on a plain JVM), `M.pills`, `M.scheduleRing` (Alarm pills) and `M.scheduleSilent` (all others, DND, daily refresh), `T.pill`. The event is the `ev` extra; keys are time << 16 | slot (slot = pill index * 6 + prayer; cursors `rk2`, `sk2`). `M.note` takes `overlay`; `O.show` no longer reads the old `ov` switch. Every place that stores pills calls `after(this)`.
- Step 10 (migration, done before the switch so nothing goes quiet): `P.migrate` (pure) and `M.migrate`, run once from `M.loc` (flag `rmv`), add the old settings as pills and skip duplicates. A prayer switched off in the old mask keeps its ringing pills, off.
- Removed from Settings and the code: the Reminder Sound rows (At Azaan, Before Iqamah, minutes, At Iqamah, the per-prayer extras), Countdown notification, Screen overlay countdown, Count up and its duration, Countdown lead time, Last 1/3 reminder, Iqamah countdown notification, Second timer to iqamah; `triRow`, `azoDial`, `focusRow`, `azoAll`, `beforeIq`, `prayerOn`, `pre`, `rings`, `P.nextRing/upcomingRings/nextSilent/key/beforeIqamah`. Still there: the Alarm Sound row, Snooze, Auto-snooze, the Timer type and Auto-dismiss rows, the overlay position and size editor, the iqamah times.

## Next
- Test on a device: defaults after the upgrade ring as before; Alarm and Notification pills at, before and after azaan/iqamah; the live countdown; Overlay before (countdown) and after (count-up); Clock timers; DND; editing a pill re-arms; a phone updated with old alarms armed re-arms itself.
- Not carried over: the count-up notification without the overlay (it needed no overlay before). Old `pm` bits are kept only as pills switched off.

## Gotchas
- The maintainer has compiled and tested everything above: good enough for now. Agent sessions have had no full Android SDK, so build new work on a device.
- Menu sits left of Dubai (`viewIdx` 0). Starting on Adirampattinam it takes two right swipes (first goes to Dubai, existing behaviour). Menu is not reachable in the Terminal style (`buildTerm` leaves `mainSv` null, so no swipe at all).
- Drags: `cur()` is the screen being dragged (`menuV` while `inMenu`, else `mainSv`); `place`, `moveSnap`, `glide`, `endPeek`, `stopSwipeAnim` all use it. `pvW` is how far the drag travels (a screen's width for location swipes, `panelW()` for the Menu). Opening: Home slides right by `pvW` and `peekMenu` parks a bitmap of the panel (`buildPanel`) on its left (`pvMenu`, `pvDir = -1`). Closing: `menuV` slides left by `pvW`, nothing is parked (`peekClose`, `pvDir = 1`, `pvSnap` null) because `buildMenu()` already holds Home beside the panel. `goMenu()` finishes both; `closeMenu()` is the tap. Bitmaps come from `snapOf`, which lays out a detached view. Location swipes (`peek`, `go`) are otherwise unchanged.
- `menuV` is wider than the screen (`w + panelW()`, set in `showMenu`): panel, then a bitmap of Home taken when it opens (so Home on view does not tick while the Menu is open). The bitmap is of the active location.
- `dispatchTouchEvent`: the branch that picks the drag is next to `peekClose()`. Menu only starts a drag to the left.
- `showMenu` calls `stopSwipeAnim()` before flipping `inMenu`, on purpose: `cur()` must still be the screen being left.
- Menu screen: `showMenu(boolean)`, `panelW()`, `buildMenu()` and `buildPanel()` just above `showConfig`. State `inMenu` (like `inConf`) is checked in `cur()`, `onBackPressed` and `tick`. `menuV` is rebuilt every open so it follows the theme.
- Menu Settings entry sets `inMenu = false` then `showConfig(true)`; Back from Settings goes Home, not back to the Menu.
- `onPause` resets `viewIdx` but not `inMenu`, so the Menu survives leaving the app.
- Expanded table: `expP` is the progress (0 Home, 1 expanded). `expStart` (gesture gate, friend toast), `expBegin`, `applyExp`, `finishExp`, `settleExp` sit above `endPeek` in M.java; the drag branch is right after `vt.addMovement` in `dispatchTouchEvent`. Sideways swipes are off while `expP > 0`.
- How it moves: `pBox[k]` (`U.Grow`) sits under each row and reports `p` times its height; `exFill` at the bottom of Home gives enough extra height for the scroll to reach the table (`expPivot` = `schedCard`'s top in the content). `U.Fit.free` turns off Fit's shrink-to-fit while expanded, else the content would rescale mid-animation.
- Pill area: closed, one glyph per type (with a count when more than one). Tap a glyph or the row (when the table is open, `expP == 1`) to open that prayer: all its pills, wrapping, which makes the table taller and the page scrolls. One prayer is open at a time (`openK`, `setOpen`). A tap outside it closes it and still goes through (`dispatchTouchEvent` wrapper over `drag`, `hitOpen`). The table closing closes it too. There is no nested scroll (the earlier `U.Cap` was removed). Glyphs: `GLYPH` and `glyph()`; `ic_bell` is 24dp, so it is bounded to 16dp like the rest.
- Changes to stored reminders call `fillAllPills()`, because "Copy from..." depends on the other prayers. The copy list (`copyK`) ends on any other touch or when the table collapses.
- Rows the glyphs leave need both `setClipChildren(false)` and `setClipToPadding(false)`, or the glyphs vanish at the padding edge.
- The last-third pill area follows `l3Show`. A rebuilt Home (theme change) starts collapsed.
- If Home is already scaled by Fit when collapsed (slightly too tall), expanding drops the scale at once: a visible jump. Not handled.
- Home may start scrolled in the expanded state if the table is taller than the screen: the swipe down collapses only when `scrollY <= expPivot`.
- `pRows[i]` is now a vertical block holding the Home row and its `pBox[i]`, so the Next highlight and the dimming of passed prayers cover the pill area too. When the expanded table is shorter than the screen, `expBegin` shares the spare height among the visible pill areas (`U.Grow.extra`), so the table fills the screen and the filler stays near zero. The last-third row (`l3Row`) is still a separate row with `pBox[5]` beside it, with no highlight.
- `Q` is not named `R` because `R` is the resource class. A damaged `rmN` entry is skipped when read, not repaired, and the next `Q.put` drops it. The dialog enforces the limits when adding (see the rules above).
- Pills are not drawn again by `draw()`; whoever changes the list must call `fillPills`. Only a pill switched off by holding it dims.
- `fillPills` hooks the pill taps and repaints the row glyphs; `flowOf(k)` finds a prayer's `U.Flow`. The dialog's chips come from `chips(names, sel, slot, onChange)`. No time limit beyond the dial's 60 minutes (a longer lead needs a different picker). The Overlay permission check is only a hint in the dialog; the banner on Home (`updateAlertBanner`) now asks for notifications, exact alarms, full-screen, overlay and battery according to the pills a person has.
- The old per-prayer settings are gone (see above); only `P.migrate` still names them. `Q.muted` (`rmm<k>`) is stored from before but nothing reads it.
- Opening a prayer adds height on top of the spare room `expBegin` shared out as `U.Grow.extra`, so a table that just fitted now scrolls a little. Not trimmed.
