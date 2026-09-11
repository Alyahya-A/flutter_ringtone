## 1.0.1

* Fix a crash in `playPreview` on Android 8.0/8.1: `Ringtone.setVolume` only exists from API 28, so it is no longer called earlier.
* Fix picked ringtone titles showing "Unknown" on Android 7–9 (`Ringtone.getTitle` works on every API level).
* `playPreview` plays on the alarm stream by default; new `usage` parameter (`RingtonePreviewUsage`).
* Picker: new `existingUri` (highlights the current choice) and `title` options.
* `RingtoneResult.isDefault` tells when the user picked the *Default* entry.
* `copyToStorage` no longer returns a path to a file that was not written: failures reach `onError` and no partial file is left behind.
* Starting a `pick` while another is open completes the first with `null` instead of leaving it pending forever.
* Build: use the Kotlin `compilerOptions` DSL.

## 1.0.0

* Initial release.
* Native ringtone picker (`pick`)
* Copy to app storage (`copyToStorage`)
* Preview play/stop (`playPreview`, `stopPreview`)
* List ringtones (`getRingtones`)
* Android only; iOS returns null/empty.
