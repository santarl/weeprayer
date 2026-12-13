# Smart DND off (experimental)

Ends Do Not Disturb early once the user has walked out of the masjid, using the phone's step counter. The existing "Turn off after Azaan" timer stays as the backstop.

## Rules (do not break)
1. **Never turn DND off inside the masjid.** When unsure, stay on. Turning off late is fine; turning off early is the bug.
2. It only ever ends DND *earlier* than the timer. It never extends it and never turns DND on.
3. The learned threshold only goes **up** automatically. Lowering is manual.
4. No location, no Wi-Fi name, no network. Steps only.

## Why steps
- GPS/network location needs background ("all the time") location, which this app does not ask for. Indoor fixes are 20-100 m off, about a masjid's size, so a "meters" setting is below the noise.
- Wi-Fi SSID also needs location permission, and tells you where you are, not that you just left.
- The step counter needs only `ACTIVITY_RECOGNITION`, works indoors, uses the low-power sensor and no GPS.

## Flow
1. Prayer DND starts as today.
2. Window opens at **estimated iqamah + 10 min**. Baseline = counter value at that moment (walking before it, e.g. to wudu, is ignored).
3. Check runs only during the window (batched sensor listener or a 30-60 s poll). Idle otherwise.
4. If steps since baseline >= threshold: turn DND off and post the undo notification.
5. Otherwise the normal timer ends DND as today.

Counter reset (reboot) or a reading below the baseline cancels the check. No step sensor: the option hides itself.

## Learning mode
Threshold starts at **0**, which means nothing is turned off automatically.
- At window open, post an ongoing notification: "Learning: tap when you've left the masjid" with a **Left** button. It says it is learning.
- Tapping **Left** records steps since baseline and turns DND off (the user really has left).
- Ignored notification: nothing recorded, timer ends DND as usual.
- After **3** confirmed exits, threshold = `min(max(recorded) + margin, cap)`; learning ends and it runs silently.
- `max`, not median: a too-early tap gives a low number and is ignored, a late tap only means turning off a bit later. Cap stops one very late tap making it never fire.

## Undo (first days after learning)
After a silent turn-off, post "Turned off early. **Undo**" for the first few days (or first N uses).
- Undo turns DND back on, then sets threshold = `steps walked at that moment + margin` (upward only).
- Past the grace period the notification is no longer posted.

## Settings and disclaimer
- Toggle and steps value live in the DND card. The steps row has a fixed hint (about 0.75 m per step, so 60 steps is roughly 45 m).
- First enable shows a disclaimer, matching the custom alarm tone one in wording and layout: experimental, may be inaccurate, turn it off if it misbehaves, contact the dev with suggestions. It also mentions the Physical activity permission prompt.
- Manual threshold edit is allowed and can lower it.

## State (names proposed)
Persistent settings, included in backups: enabled flag, threshold, learned-exit list, undo-grace counter.
Transient, must be added to `SKIP` in `M.java` so backups leave them out: window baseline, window-open time, pending-undo marker.

## Known weak spots
- Walking at the masjid (shoe rack, wudu area) can look like leaving. The +10 min delay and the upward-only threshold are the mitigation.
- One threshold for all masjids; per-masjid would need location or Wi-Fi.
- Phone left in a bag or on a shelf: no steps, so the timer ends DND.
- Driving off without walking: same.

## Status
All three patches below are implemented. Silent turn-off polls every 60 s during the window; Undo is offered for the first 15 automatic turn-offs.

## Patch plan
1. Step window + learning flow (threshold 0, Left notification, learned threshold).
2. Disclaimer and Settings UI.
3. Silent turn-off, Undo notification and upward bump.
