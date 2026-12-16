# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu is a real screen left of Home: both directions follow the finger with the other screen parked beside it, and slide on with `glide`.

## Next
- Step 2: static Reminders screen (prayer rows + add button area), reachable from a new Menu entry. Add the entry in `buildMenu()` next to the Settings row.

## Gotchas
- Not compiled or run: the session had no JDK/Android SDK. Build and try the swipe on a device first.
- Menu sits left of Dubai (`viewIdx` 0). Starting on Adirampattinam it takes two right swipes (first goes to Dubai, existing behaviour). Menu is not reachable in the Terminal style (`buildTerm` leaves `mainSv` null, so no swipe at all).
- Parked screens: `cur()` is the screen being dragged (`menuV` while `inMenu`, else `mainSv`); `place`, `moveSnap`, `glide`, `endPeek`, `stopSwipeAnim` all use it. `pvMenu` marks that the parked bitmap is the Menu (`peekMenu`, left of Home, `pvDir = -1`) or Home (`peekHome`, right of the Menu, `pvDir = 1`); `goMenu()` finishes it. Bitmaps come from `snapOf`, which lays out a detached view. Location swipes (`peek`, `go`) are unchanged.
- `dispatchTouchEvent`: the branch that picks the peek is next to `peekHome()`. Menu only starts a drag to the left.
- `showMenu` calls `stopSwipeAnim()` before flipping `inMenu`, on purpose: `cur()` must still be the screen being left.
- Menu screen: `showMenu(boolean)` and `buildMenu()` just above `showConfig`. State `inMenu` (like `inConf`) is checked in `cur()`, `onBackPressed` and `tick`. `menuV` is rebuilt every open so it follows the theme.
- Menu Settings entry sets `inMenu = false` then `showConfig(true)`; Back from Settings goes Home, not back to the Menu.
- `onPause` resets `viewIdx` but not `inMenu`, so the Menu survives leaving the app.
- Step 2 will probably want a shared screen helper for the top bar (back + title); `buildConfig()` and `buildMenu()` each build their own copy for now.
