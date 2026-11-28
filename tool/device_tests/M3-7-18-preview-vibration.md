# M3 step 7: optional vibration with the preview (#18)

`playPreview(uri, vibrate: true)` vibrates while the sound plays, with an optional `vibrationPattern` (default: vibrate 800 ms, pause 800 ms, repeated). The plugin declares no permission; the app must add `VIBRATE` to its own manifest. Without it, `vibrate: true` is silently ignored. The example app declares it.

## Which devices matter

- **Android 7 to 7.1** (no `VibrationEffect`), **Android 8 to 11** (`VibrationEffect`) and **Android 12 or newer** (`VibratorManager`): three code paths, check one phone of each if you can.
- **Samsung (One UI):** has its own vibration intensity sliders (Settings > Sounds and vibration > Vibration intensity) and vibration patterns; check the preview follows the **alarm** / **ringtone** / **notification** intensity.
- A tablet or phone **without a vibrator** (vibration must be skipped without errors).

## Setup

1. Run the example app (see [README.md](README.md)).
2. Turn on vibration in the phone's sound settings, and set all vibration intensity sliders to the middle (Samsung).
3. Tap **Run getRingtones()**.

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | Leave **vibrate** off and tap a row. | The sound plays with no vibration. |
| 2 | Turn **vibrate** on and tap a long ringtone row. | The sound plays and the phone vibrates: about 0.8 s on, 0.8 s off, again and again. |
| 3 | Tap **pausePreview**, then **resumePreview**. | Vibration stops while paused and starts again on resume. |
| 4 | Tap **stopPreview**. | Sound and vibration stop at once. |
| 5 | With **vibrate** on, play a short notification sound (turn on the **notifications** chip and reload the list) and let it end. | Vibration stops when the sound ends. |
| 6 | With **vibrate** and **loop** on, tap **Play beep.wav**. | Beeps and vibration repeat until **stopPreview**. |
| 7 | With **vibrate** on, tap one row, then another row while it plays. | Vibration keeps its rhythm for the new sound (it restarts) and stops with **stopPreview**. |
| 8 | Choose usage **alarm**, start a vibrating preview, and change the alarm vibration setting (Samsung: Vibration intensity, "Alarm" or "Ringtone and notification"; Android 13+: Settings > Sound > Vibration and haptics). | The preview's vibration follows the setting for its usage. Note which usage follows which slider. |
| 9 | Put the phone in **silent** mode (not vibrate), usage **ringtone**, vibrate on, and play a row. | Note what happens: sound and vibration may both be muted by the system for the ringtone stream. |
| 10 | Remove the permission to check the "ignored" case: delete the `<uses-permission android:name="android.permission.VIBRATE" />` line from `example/android/app/src/main/AndroidManifest.xml`, run `flutter run` again (uninstall the app first if the phone keeps the old permission), turn **vibrate** on and tap a row. | The sound plays, there is no vibration, and nothing crashes. Put the line back afterwards. |
| 11 | On a device without a vibrator (tablet), turn **vibrate** on and tap a row. | The sound plays, nothing crashes. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
