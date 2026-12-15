# Spatial UX rework: progress

Plan: section 7 of `ui_design_proposals.md`. One atomic commit per step on `ux/spatial-ux-rework`.

## Done
- Step 1: left Menu screen, swipe right from the first location (Dubai), one entry "Settings" that opens the old Settings.
- Menu is a real screen left of Home: both directions follow the finger with the other screen parked beside it, and slide on with `glide`.

- Step 2: static Reminders screen: Fajr..Isha and Last 1/3 of Night rows, each with a "+" pill that does nothing yet. Menu has a new "Reminders" entry under Settings.
- Step 3: swipe up on Home opens Reminders (`upToRem`), only when Home cannot scroll either way. On a friend's location it toasts instead ("Reminders are only supported for the current location for now", once per touch). Back from there goes Home (`remHome`, `backRem`).

- Step 3b: the swipe up now follows the finger and the rows tween. Reminders is drawn into a bitmap parked under Home; Home fades and slides up, Reminders fades in, and each prayer's name, time and bell fly from Home to their place on Reminders. Release past 35% of the height or a fast flick opens, else it eases back.

## Next
- Step 4: reminder data model and storage (a list per prayer), no scheduling.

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
- Step 3 gesture: the `upDrag` handling is right after `vt.addMovement` in `dispatchTouchEvent`; the start branch is just before the final `else` of the `!dragging` block. `upToRem` (start), `applyUp(p)`, `finishUp`, `endUp`, `dup`, `at` sit above `buildRem`. `stopSwipeAnim` cancels `upAnim` and calls `endUp`.
- Shared elements: `remEl[k*3 + 0..2]` are Reminders' name, time, bell of row k (k = 5 is Last 1/3, whose Home views are `l3Name`, `l3Time`, `l3Bell`). `buildRem` makes them with `dup(homeView)`, same text, style and exact size as Home's, in a header with Home's bar and padding. Only views visible on Home fly; others just fade in with the bitmap. Reminders now shows the time and a (dead) bell per row: Home's current state is copied when it is built.
- Assumes nothing scrolls (`at` ignores scroll) and that `mainSv`'s parent has the same origin as the window content, as `peekMenu` does.
- No swipe down from Reminders yet (the plan's "reverse"): `dispatchTouchEvent` returns early on `inRem`. `showRem(false)` still does nothing; leaving is always via `showMenu`.
- `upToRem` checks `mainSv.canScrollVertically` both ways: with a short list it never scrolls so the gesture is free; if the list scrolls on a small screen there is no swipe-up entry, only the Menu one.
- Terminal style: `mainSv` is null so `cur()` is null and the early return keeps this away.
