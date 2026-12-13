# TV build (idea, not started)

Notes from a code read, not from running the app. Test on an Android TV emulator first.

## What probably works
- Views are plain and clickable, and clickable views are focusable by default on Android 8+ (minSdk is 26), so D-pad / keyboard focus should move between rows, switches and pills by position.
- No key handling, focus code or focus styling exists anywhere today.

## Likely broken or missing
- **No visible focus.** Rows and pills use custom backgrounds, so nothing shows where the focus is. This alone makes it close to unusable on a TV.
- **Touch-only screens.** Main screen swipe preview, the alarm screen slide handle (`K`: snooze/stop), the overlay editor (`V`: drag, pinch). Only the alarm screen matters on a TV; it needs a key way to dismiss.
- **Steppers** are text fields: works, but opens the on-screen keyboard.

## Needed beyond the UI
- Manifest: Leanback launcher category, a banner image, touchscreen not required, Leanback optional if one APK should serve phones and TVs.
- Settings rows that open system pages (DND access, battery, overlay, full-screen alarm, notification channel) may not resolve on TV and would crash on an unhandled intent. Hide them on TV.
- Not applicable on TV: the widget, Smart DND and the step counter, keep-alive and battery rows.
- Notifications and alarm sound / full-screen behaviour differ by TV device.

## Suggested order
1. Manifest entries and a focus style for rows and pills.
2. Run on an Android TV emulator and judge.
3. Any-key dismiss on the alarm screen.
4. Hide TV-irrelevant rows behind a TV check (`UiModeManager`).

## Process
Major change under `AGENTS.md`: needs a proposal and the maintainer's reply first. A separate TV flavour would also touch the build and workflows.
