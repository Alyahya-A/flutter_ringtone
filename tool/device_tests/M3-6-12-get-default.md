# M3 step 6: `getDefault` reads the device's default sounds (#12)

`FlutterRingtone.getDefault(RingtoneType.alarm / ringtone / notification)` returns the uri and title of the sound set in the phone's sound settings, or `null` when that default is silent. No permission is needed.

## Which devices matter

- Any Android version; check one phone on **Android 9 or older** and one on **Android 10 or newer** (media uris changed with scoped storage).
- **Samsung (One UI):** dual-SIM Samsung phones have a separate ringtone for SIM 2. `getDefault(RingtoneType.ringtone)` is expected to return the main (SIM 1) ringtone; note what SIM 2 shows.
- A phone where a default is set to a **custom sound** you added yourself (a file in shared storage).

## Setup

1. Write down the phone's current default **ringtone**, **notification sound** and **alarm sound** (Settings > Sounds and vibration, or Settings > Sound; the alarm sound is in the Clock app on some phones).
2. Run the example app (see [README.md](README.md)).

## Steps

| # | Step | Expected result |
| --- | --- | --- |
| 1 | Tap **Run getDefault()**. | Three rows: `alarm`, `ringtone`, `notification`. Each title matches what you wrote down, and each uri starts with `content://` (not `content://settings/`). |
| 2 | Tap each of the three rows. | Each plays the matching default sound. |
| 3 | In the phone's settings, change the default ringtone to another sound. Go back to the app and tap **Run getDefault()** again. | The `ringtone` row shows the new sound. |
| 4 | Set the default notification sound to **None / Silent**, then tap **Run getDefault()**. | The `notification` row shows `(silent or not set)`. Set it back afterwards. |
| 5 | If you can, set a custom sound (a file you added) as the default ringtone, then tap **Run getDefault()** and tap the row. | The row shows its title (or `Unknown` if the phone hides it) and the sound plays. |
| 6 | Tap **Run pick()**: the picker opens; cancel it. Then compare with **Run getDefault()**. | Nothing changed: `getDefault` only reads the settings. |
| 7 | On a dual-SIM Samsung: set different ringtones for SIM 1 and SIM 2, then tap **Run getDefault()**. | The `ringtone` row shows the SIM 1 ringtone. Note in the table what you see. |

## Results

| Phone (model) | Android / One UI | Steps passed | Failed steps and notes |
| --- | --- | --- | --- |
| | | | |
| | | | |
