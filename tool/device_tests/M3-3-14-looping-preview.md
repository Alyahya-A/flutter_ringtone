# M3 step 3: looping preview (#14)

`playPreview(uri, loop: true)` plays the sound again from the start until `stopPreview` (or a new preview) ends it. A looping preview never reports `completed`.

## Which devices matter

- Any Android version; check one phone on **Android 8.1 or older** and one on **Android 9 or newer**.
- **Samsung (One UI):** check that the loop has no long silent gap and that the phone's own sound settings do not stop it.
- A phone with a **custom ringtone** in shared storage: such sounds play through the system `Ringtone` fallback, which loops by restarting the sound (a short gap is expected).

## Setup

1. Run the example app (see [README.md](README.md)).
2. Set the phone's alarm volume to about half.
3. Turn on the **notifications** chip and tap **Run getRingtones()**, so short sounds are in the list.

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | Leave **loop** off. Tap a short notification sound and wait. | It plays once. The block shows `completed` when it ends. |
| 2 | Turn **loop** on. Tap the same sound and wait at least 3 times its length. | It plays again and again with no long pause between rounds. The block keeps showing `started`, never `completed`. |
| 3 | While it loops, tap **isPreviewPlaying()**. | Shows `true`. |
| 4 | Tap **stopPreview**. | The sound stops right away and the block shows `stopped`. |
| 5 | With **loop** on, tap a long ringtone, then tap another row while it plays. | The first stops, the second plays and loops. |
| 6 | With **loop** on, start a sound and lock the screen for 30 seconds. | It keeps looping while the screen is locked (until you unlock and stop it). |
| 7 | While a sound loops, set volume to **0.2** and tap the same row again. | It starts over, quieter, and keeps looping. |
| 8 | If you have a custom ringtone in shared storage: turn **loop** on, pick it with **Run pick()**, tap **playPreview** and wait past its end. | It starts again after a short gap (up to about a quarter second) and keeps looping until **stopPreview**. |
| 9 | With **loop** on, start a sound and swipe the app away from the recent apps screen. | The sound stops. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
