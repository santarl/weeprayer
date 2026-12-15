# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu: swipe left on the Menu goes back Home (no slide animation, plain switch).

## Next
- Step 2: static Reminders screen (prayer rows + add button area), reachable from a new Menu entry. Add the entry in `buildMenu()` next to the Settings row.

## Gotchas
- Not compiled or run: the session had no JDK/Android SDK. Build and try the swipe on a device first.
- Menu sits left of Dubai (`viewIdx` 0). Starting on Adirampattinam it takes two right swipes (first goes to Dubai, existing behaviour). Menu is not reachable in the Terminal style (`buildTerm` leaves `mainSv` null, so no swipe at all).
- Swipe code: `dispatchTouchEvent` in `M.java` (search `boolean menu = pvDir > 0`). `pvDir > 0` means no screen on the left. The drag follows the finger fully in that case (was a 0.25 resist, see `place(...)` in the same method). Release past a third or flick runs `glide(width, ...)` then `showMenu(true)`.
- Menu swipe-left: top of `dispatchTouchEvent` (`if (inMenu)` block); fires on release after about 80dp or a quarter of the width, mostly horizontal. It does not follow the finger; a slide could reuse `glide` once the Menu is a parked screen like `pvSnap`.
- Menu screen: `showMenu(boolean)` and `buildMenu()` just above `showConfig`. State `inMenu` (like `inConf`) is checked in `dispatchTouchEvent`, `onBackPressed` and `tick`. `menuV` is rebuilt every open so it follows the theme.
- Menu Settings entry sets `inMenu = false` then `showConfig(true)`; Back from Settings goes Home, not back to the Menu.
- `onPause` resets `viewIdx` but not `inMenu`, so the Menu survives leaving the app.
- Step 2 will probably want a shared screen helper for the top bar (back + title); `buildConfig()` and `buildMenu()` each build their own copy for now.
