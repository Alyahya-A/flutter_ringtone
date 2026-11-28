# M3 step 1: MediaPlayer previews and volume on Android 8.1 and older (#16)

Previews now play with `MediaPlayer` instead of `Ringtone`. The `volume` of `playPreview` used to be ignored before Android 9; it should now work on every version. Everything else about previews should behave as before.

## Which devices matter

- **Android 8.1 and older (API 27 and lower):** the main target of the fix. Before, volume had no effect there.
- **Android 9 and newer:** check that nothing changed (volume already worked).
- **Samsung (One UI):** custom sound handling and the *Default* entry differ from Pixel.
- Any phone with a **custom ringtone** you added yourself (a sound file in shared storage), to check the fallback to the system `Ringtone`.

## Setup

1. Run the example app (see [README.md](README.md)).
2. Set the phone's **alarm**, **ring**, **notification** and **media** volume to about half.
3. In the app, tap **Run getRingtones()** so the list of sounds appears.

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | In *playPreview / stopPreview*, set **volume 1.0** and usage **alarm**. Tap a row in the getRingtones list. | The sound plays at the level of the alarm volume slider. |
| 2 | Set **volume 0.2** and tap the same row. | The sound plays clearly quieter than in step 1. On Android 8.1 and older this is the fix: before, it played as loud as step 1. |
| 3 | Set **volume 0.0** and tap the same row. | Nothing is heard. |
| 4 | Set **volume 0.6**, tap a row, then tap **stopPreview** while it plays. | The sound stops right away. |
| 5 | Tap one row, then quickly another row. | The first sound stops and only the second plays. |
| 6 | Choose usage **ringtone**, tap a row, and move the phone's **ring** volume up and down while it plays (volume keys, then the settings arrow). | The ring slider changes how loud the preview is. The alarm slider does not. |
| 7 | Repeat step 6 with **notification** (notification slider) and **media** (media slider). | The matching slider changes the preview volume. |
| 8 | Tap **Run pick()**, choose the **Default** entry (top of the list), then tap **playPreview**. | The current default sound plays. |
| 9 | Tap **Run pick()**, choose a normal sound, then tap **playPreview** at volume 0.2 and then at 1.0. | Both play, the first one quieter. |
| 10 | If the phone has a custom ringtone you added yourself: pick it with **Run pick()**, then tap **playPreview**. | It plays (through the system `Ringtone` if the app cannot open the file). On Android 8.1 and older, volume may not change for this sound only. |
| 11 | Start a long sound, then press the phone's **Home** button. | The sound keeps playing until it ends (the app is only in the background), the same as version 1.0.2. |
| 12 | Start a long sound, open the recent apps screen and swipe the example app away. | The sound stops. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
