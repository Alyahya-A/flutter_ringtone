# M3 step 5: play app assets and files with `playPreview` (#17)

`playPreview` now also takes `asset:///<key>` (an asset from the app's `pubspec.yaml`) and file paths or `file://` URIs, for example the path `copyToStorage` returns. Assets and files that cannot be opened play nothing.

## Which devices matter

- Any Android version; check one phone on **Android 8.1 or older** and one on **Android 13 or newer**.
- **Samsung (One UI):** check the copied file plays the same as the original.

## Setup

1. Run the example app (see [README.md](README.md)). The example ships `assets/sounds/beep.wav` (1.5 seconds of beeps).
2. Set the phone's alarm volume to about half; leave **loop** off and volume at 0.6.

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | In *playPreview with an asset*, tap **Play beep.wav**. | You hear 1.5 seconds of beeps. The *playPreview / stopPreview* block shows `started asset:///assets/sounds/beep.wav`, then `completed`. The position bar shows a length of about `0:01.5`. |
| 2 | Turn **loop** on and tap **Play beep.wav**. | The beeps repeat until you tap **stopPreview**. |
| 3 | Tap **Missing asset**. | Nothing is heard (no fallback ring), no new event, and nothing crashes. |
| 4 | Tap **Run pick()** and pick a sound, then **Run copyToStorage()**. | The block shows the path of the copy (`.../files/ringtones/example_ringtone.<ext>`). |
| 5 | Tap **Play the copy**. | The copied sound plays and sounds the same as the original (tap **playPreview** to compare). The block shows `started` with the file path. |
| 6 | With the copy playing, use **pausePreview**, **resumePreview** and the position bar. | Pause, resume and seek work for the file too. |
| 7 | Change usage to **notification** and tap **Play beep.wav** while moving the notification volume slider. | The notification slider changes the beep volume. |
| 8 | Set volume to **0.2** and tap **Play beep.wav**, then **1.0** and tap it again. | The first is quieter, also on Android 8.1 and older. |
| 9 | Tap **Play beep.wav** with the phone in silent / vibrate mode, usage **media**. | The beeps play at the media volume (media is not muted by silent mode). |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
