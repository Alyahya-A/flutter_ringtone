## 1.0.0

* Initial release (Android only; on other platforms calls return `null` / `[]`).
* `pick`: opens the native ringtone picker. Supports `existingUri` and `title`, and `RingtoneResult.isDefault` tells when the *Default* entry was picked.
* `copyToStorage`: copies a ringtone to `filesDir/ringtones/` on a background thread, including the picker's *Default* entry. Failures reach `onError`, and no partial file is left behind.
* `playPreview` / `stopPreview`: preview playback on the alarm stream by default (`RingtonePreviewUsage`), with volume on API 28+.
* `getRingtones`: lists system sounds for a custom picker, deduplicated by URI and sorted by title.
* No permissions or manifest changes required.
