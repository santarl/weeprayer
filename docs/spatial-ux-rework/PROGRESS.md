# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu is a real screen left of Home: both directions follow the finger with the other screen parked beside it, and slide on with `glide`.

- Step 2: static Reminders screen: Fajr..Isha and Last 1/3 of Night rows, each with a "+" pill that does nothing yet. Menu has a new "Reminders" entry under Settings.

## Next
- Step 3: swipe up from Home into the Reminders screen (only when the list cannot scroll), shared-element tween, toast on friend locations. Reuse `showRem(true)`; it is opened from the Menu today.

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
- Reminders screen: `showRem(boolean)` and `buildRem()` sit just above `showConfig`. State `inRem`; it is checked in `tick`, `dispatchTouchEvent` (early return, so no swipe on it yet) and `onBackPressed` (Back goes to the Menu via `showMenu(true)`). `cur()` does not know `inRem`; fine while it has no swipe, but step 3 must add it if the screen is dragged.
- `showRem(false)` only clears `inRem`; nothing calls it. Whoever leaves the screen (e.g. step 3's swipe down Home) must set the content view back to `mainV` like `showMenu(false)` does.
- Rows use `COL[k]` for the "+" outline; `buildRem()` copies the top bar of `buildMenu()` (third copy with `buildConfig`). Factor out a helper when a fourth screen needs it.
- Not compiled either: still no JDK/Android SDK in the session.
