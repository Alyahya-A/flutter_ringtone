# M3 step 2: preview state, `isPreviewPlaying` and `previewEvents` (#13)

The app can now ask whether a preview is playing (`isPreviewPlaying()`) and listen to `previewEvents`, which reports `started`, `stopped` and `completed` with the uri of the sound.

## Which devices matter

- Any Android version; check at least one phone on **Android 8.1 or older** and one on **Android 13 or newer**.
- **Samsung (One UI):** Samsung ships long ringtones and short notification sounds, which covers both the `stopped` and the `completed` cases.
- A phone with a **custom ringtone** you added yourself, to check events for sounds played by the system `Ringtone` fallback.

## Setup

1. Run the example app (see [README.md](README.md)).
2. Set the phone's alarm volume to about half.
3. In the app, tap **Run getRingtones()**. Each row shows a note icon; the row that is playing shows a speaker icon.
4. The *playPreview / stopPreview* block shows the last event as `previewEvents → <state> <uri>`.

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | Before playing anything, tap **isPreviewPlaying()**. | Shows `isPreviewPlaying() → false`. |
| 2 | Tap a long ringtone row in the list. | The sound plays, the row shows the speaker icon, and the block shows `previewEvents → started content://...` with that row's uri. |
| 3 | While it plays, tap **isPreviewPlaying()**. | Shows `true`. |
| 4 | Tap **stopPreview**. | The sound stops, the speaker icon goes away, and the block shows `stopped` with the same uri. |
| 5 | Tap **isPreviewPlaying()**. | Shows `false`. |
| 6 | Tap one row, then another row while the first plays. | The speaker icon moves to the second row. The last event is `started` with the second uri (a `stopped` for the first one came just before it). |
| 7 | Tap **stopPreview**, then tap **stopPreview** again. | The second tap changes nothing: no new event. |
| 8 | Turn on the **notifications** chip next to **Run getRingtones()** and tap it again. Tap a short notification sound and wait until it ends. | When the sound ends on its own, the block shows `completed` and **isPreviewPlaying()** shows `false`. |
| 9 | If you have a custom ringtone in shared storage: pick it with **Run pick()**, tap **playPreview**, wait for the end. | `started` when it begins. `completed` within about a second after it ends (the system `Ringtone` fallback is checked 4 times a second). |
| 10 | Start a long sound, press **Home**, wait 5 seconds, open the app again. | The sound kept playing, and the block still shows `started`. |
| 11 | Rotate the phone while a sound plays. | The sound keeps playing and the block still shows `started`. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
