# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu is a real screen left of Home: both directions follow the finger with the other screen parked beside it, and slide on with `glide`.

- Step 2 (replaces the earlier separate-screen steps 2, 3 and 3b, which were dropped): swipe up on Home expands the timetable in place. A pill area under each prayer (wraps to 2 lines, then scrolls; only the dead "+" pill for now), Home scrolls so the table is at the top, the hero and header are out of view. Swipe down at the top, or Back, collapses it. Menu has a "Reminders" entry that opens Home with the table expanded. Step 3 of the plan is merged into this.

## Next
- Step 4: reminder data model and storage (a list per prayer), no scheduling. Step 5 renders the list into `pBox[k]`'s `Flow` (see `pillBox`).

## Gotchas
- Not compiled or run: the session had no JDK/Android SDK. Build and try the swipe on a device first.
- Menu sits left of Dubai (`viewIdx` 0). Starting on Adirampattinam it takes two right swipes (first goes to Dubai, existing behaviour). Menu is not reachable in the Terminal style (`buildTerm` leaves `mainSv` null, so no swipe at all).
- Parked screens: `cur()` is the screen being dragged (`menuV` while `inMenu`, else `mainSv`); `place`, `moveSnap`, `glide`, `endPeek`, `stopSwipeAnim` all use it. `pvMenu` marks that the parked bitmap is the Menu (`peekMenu`, left of Home, `pvDir = -1`) or Home (`peekHome`, right of the Menu, `pvDir = 1`); `goMenu()` finishes it. Bitmaps come from `snapOf`, which lays out a detached view. Location swipes (`peek`, `go`) are unchanged.
- `dispatchTouchEvent`: the branch that picks the peek is next to `peekHome()`. Menu only starts a drag to the left.
- `showMenu` calls `stopSwipeAnim()` before flipping `inMenu`, on purpose: `cur()` must still be the screen being left.
- Menu screen: `showMenu(boolean)` and `buildMenu()` just above `showConfig`. State `inMenu` (like `inConf`) is checked in `cur()`, `onBackPressed` and `tick`. `menuV` is rebuilt every open so it follows the theme.
- Menu Settings entry sets `inMenu = false` then `showConfig(true)`; Back from Settings goes Home, not back to the Menu.
- `onPause` resets `viewIdx` but not `inMenu`, so the Menu survives leaving the app.
- Expanded table: `expP` is the progress (0 Home, 1 expanded). `expStart` (gesture gate, friend toast), `expBegin`, `applyExp`, `finishExp`, `settleExp` sit above `endPeek` in M.java; the drag branch is right after `vt.addMovement` in `dispatchTouchEvent`. Sideways swipes are off while `expP > 0`.
- How it moves: `pBox[k]` (`U.Grow`) sits under each row and reports `p` times its height; `exFill` at the bottom of Home gives enough extra height for the scroll to reach the table (`expPivot` = `schedCard`'s top in the content). `U.Fit.free` turns off Fit's shrink-to-fit while expanded, else the content would rescale mid-animation.
- `U.Cap` caps the pill `U.Flow` at two lines and scrolls beyond (it asks its parent not to take the drag). A swipe down that starts on a pill area that scrolls may still collapse the table: not handled.
- The last-third pill area follows `l3Show`. A rebuilt Home (theme change) starts collapsed.
- If Home is already scaled by Fit when collapsed (slightly too tall), expanding drops the scale at once: a visible jump. Not handled.
- Home may start scrolled in the expanded state if the table is taller than the screen: the swipe down collapses only when `scrollY <= expPivot`.
- The footer (`footerText`) fades out as the table opens and is GONE once expanded; `expBegin` subtracts its height from the content when it sizes `exFill`, and `applyExp` brings it back on collapse.
