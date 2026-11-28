## Unreleased

* Previews play with `MediaPlayer` instead of `Ringtone`, which the next playback features build on. Sounds the app cannot open itself still play through the system `Ringtone`.
* `playPreview` applies `volume` on Android 8.1 and older too (#16). Before, it was ignored below Android 9.
* `playPreview` completes once the sound starts playing, or when it cannot be played.
* New: `vibrate` and `vibrationPattern` on `playPreview`: optional vibration while a preview plays (#18). The plugin still declares no permission: apps that want it add `VIBRATE` to their own manifest, and without it `vibrate` is ignored.
* New: `FlutterRingtone.getDefault(RingtoneType)`, the device's current default ringtone, alarm or notification sound (uri and title). No permission needed (#12).
* `playPreview` plays app assets (`asset:///<key>`) and files, such as the result of `copyToStorage` (#17).
* New: `pausePreview`, `resumePreview` and `seekPreview`, a `paused` preview state, and `previewPositions`, a stream of positions for progress bars (#15).
* New: `loop` parameter on `playPreview`, to play a preview again until it is stopped (#14).
* New: `FlutterRingtonePlatform.playPreviewWithOptions` and `RingtonePreviewOptions`, for previews with the newer options. It calls `playPreview` by default, so existing platform implementations and test fakes keep working.
* New: `FlutterRingtone.previewEvents`, a broadcast stream of preview state changes (`started`, `stopped`, `completed`), and `FlutterRingtone.isPreviewPlaying()` (#13).

## 1.0.2

* `getRingtones` sends the full 64-bit MediaStore id instead of truncating it to 32 bits.
* `copyToStorage`, `getRingtones` and `playPreview` work without an attached activity, for example on a background engine. Only `pick` needs an open screen.
* `copyToStorage` keeps the source file's extension, and uses Android's `MimeTypeMap` for less common formats. Before, a sound whose type was not found was named `.mp3`.
* README: documents what `copyToStorage` reports when a sound cannot be read, and the pick screenshot shows the Pixel and Samsung pickers.

## 1.0.1

* Moves the Android build to built-in Kotlin, so the plugin builds in apps on AGP 9 (Flutter 3.50 and newer).
* Raises the minimum to Flutter 3.44 and Dart 3.12. Apps on older Flutter versions keep using 1.0.0.
* Documents `FlutterRingtonePlatform` and its methods.
* README: screenshots in one row and refreshed badges.

## 1.0.0

* Initial release (Android only; on other platforms calls return `null` / `[]`).
* `pick`: opens the native ringtone picker. Supports `existingUri` and `title`, and `RingtoneResult.isDefault` tells when the *Default* entry was picked.
* `copyToStorage`: copies a ringtone to `filesDir/ringtones/` on a background thread, including the picker's *Default* entry. Failures reach `onError`, and no partial file is left behind.
* `playPreview` / `stopPreview`: preview playback on the alarm stream by default (`RingtonePreviewUsage`), with volume on API 28+.
* `getRingtones`: lists system sounds for a custom picker, deduplicated by URI and sorted by title.
* No permissions or manifest changes required.
