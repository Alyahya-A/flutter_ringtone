# M3 step 4: pause, resume, seek and positions (#15)

New: `pausePreview`, `resumePreview`, `seekPreview` and the `previewPositions` stream. A paused preview sends the `paused` state; resuming sends `started` again.

## Which devices matter

- Any Android version; check one phone on **Android 8.1 or older** and one on **Android 13 or newer**.
- **Samsung (One UI):** long Samsung ringtones are good for seeking.
- A phone with a **custom ringtone** in shared storage: such sounds play through the system `Ringtone` fallback, which cannot pause or seek (expected).

## Setup

1. Run the example app (see [README.md](README.md)).
2. Set the phone's alarm volume to about half; leave **loop** off.
3. Tap **Run getRingtones()**.
4. The *playPreview / stopPreview* block has **pausePreview** and **resumePreview** buttons and a position bar (`time | slider | length`).

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | Tap a long ringtone row. | It plays. The position bar fills up and the time counts up about 5 times a second. The length on the right matches the sound. |
| 2 | Tap **pausePreview**. | The sound stops, the bar stops moving, and the block shows `paused`. **isPreviewPlaying()** shows `false`. |
| 3 | Wait 5 seconds, then tap **resumePreview**. | The sound goes on from where it paused (not from the start). The bar moves again and the block shows `started`. |
| 4 | Drag the slider to about the middle while it plays. | The sound jumps there and goes on. The time matches where you let go. |
| 5 | Tap **pausePreview**, drag the slider to near the start, then tap **resumePreview**. | It plays from where you dragged to. |
| 6 | Drag the slider to the very end. | The sound ends, and the block shows `completed` (or `started` again if **loop** is on). |
| 7 | Tap **pausePreview** when nothing is playing, then **resumePreview**. | Nothing happens and nothing crashes. |
| 8 | Tap a row, pause it, then tap **stopPreview**. | The block shows `stopped`; the position bar resets to `-:--`. |
| 9 | Tap a row, pause it, then tap a different row. | The new sound plays from its start. |
| 10 | Turn **loop** on, play a short notification sound (turn on the **notifications** chip and reload the list), pause and resume it a few times. | Pause and resume work, and the sound keeps looping after resume. |
| 11 | Pause a sound and press **Home**, wait 10 seconds, open the app, tap **resumePreview**. | It resumes from the same place. |
| 12 | If you have a custom ringtone in shared storage: pick it with **Run pick()**, tap **playPreview**, then **pausePreview** and drag the slider. | It keeps playing (the system `Ringtone` cannot pause), and the position bar stays at `-:--`. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
