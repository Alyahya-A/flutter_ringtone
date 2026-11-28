# Roadmap

What is planned for `flutter_ringtone`, grouped into milestones. Milestones are in a rough order of priority but have no dates or version numbers: each one ships as a release when it is ready, and items can move between milestones. Breaking changes (Milestone 8) will ship as a new major version. Ideas and requests are welcome in the [issue tracker](https://github.com/alyahya-a/flutter_ringtone/issues).

**Legend:** 🐞 fix · 🔧 maintenance · ✨ feature · 📚 docs · ⚠️ breaking change

---

## Feature overview

| Feature | Milestone | Android | iOS |
| --- | --- | :---: | :---: |
| **Native system ringtone picker** (`pick`) | released | ✅ | ❌ no system picker on iOS |
| Picker options: title, current choice, Default / Silent entries | released | ✅ | ❌ |
| `isDefault` flag on the picked sound | released | ✅ | ❌ |
| **Copy a sound to app storage** (`copyToStorage`) | released | ✅ | 🔜 M7 (to `Library/Sounds`) |
| Safe file names, no partial files, background copy | released | ✅ | 🔜 M7 |
| **Preview a sound** (`playPreview` / `stopPreview`) | released | ✅ | 🔜 M7 |
| Preview on a chosen audio stream (alarm, ringtone, …) | released | ✅ | 🔜 M7 (audio session) |
| **List system sounds** (`getRingtones`) | released | ✅ | ⚠️ M7, app-bundled sounds only |
| Works without an open screen (copy, list, preview) | released | ✅ | 🔜 M7 |
| Read the device's default ringtone / alarm / notification sound | M3 (next release) | ✅ | ❌ no API on iOS |
| Preview state (`isPreviewPlaying`, `previewEvents`) | M3 (next release) | ✅ | 🔜 M7 |
| Looping preview | M3 (next release) | ✅ | 🔜 M7 |
| Pause, resume and seek | M3 (next release) | ✅ | 🔜 M7 |
| Volume on Android 8.1 and older | M3 (next release) | ✅ | n/a |
| Play app assets and files | M3 (next release) | ✅ | 🔜 M7 |
| Vibration with the preview (opt-in) | M3 (next release) | ✅ | 🔜 M7 (fixed pattern only) |
| Sound details (duration, type, size) | 🔜 M4 | 🔜 | 🔜 M7 |
| Manage copied files (list, delete, clear) | 🔜 M4 | 🔜 | 🔜 M7 |
| Copy to a chosen folder / export via "Save as" | 🔜 M4 | 🔜 | 🔜 M7 |
| Pick any audio file from storage | 🔜 M4 | 🔜 | 🔜 M7 (Files app) |
| Shareable `content://` URI for notification / alarm sounds | 🔜 M4 | 🔜 | n/a (iOS uses `Library/Sounds`) |
| **Ready-made picker widget** (sheet / screen, search, sections) | 🔜 M5 | 🔜 | 🔜 M7 |
| Multi-select in the picker widget | 🔜 M5 | 🔜 | 🔜 M7 |
| Add a custom sound to the system sound list | 🔜 M6 | 🔜 | ❌ no API on iOS |
| Set a sound as the device default (opt-in permission) | 🔜 M6 | 🔜 | ❌ no API on iOS |
| Typed errors, single ringtone-type setting | 🔜 M8 | 🔜 | 🔜 |

✅ available · 🔜 planned (M = milestone) · ⚠️ limited · ❌ not possible on that platform · n/a: not needed

---

## ✅ Released: 1.0.0

- Native ringtone picker (`pick`) with `existingUri`, `title` and `isDefault`.
- `copyToStorage` on a background thread, including the picker's *Default* entry; safe file names, no partial files.
- `playPreview` / `stopPreview` on a chosen audio stream (alarm by default).
- `getRingtones` for custom pickers, de-duplicated and sorted.
- 160/160 pub points, verified publisher, screenshots, publishing from GitHub Actions.

---

## Milestone 1: maintenance (done, ships in 1.0.1)

- [x] 🔧 Move the Android build to Flutter's **built-in Kotlin** setup (pub.dev flags the current Kotlin plugin setup as legacy; it may affect scoring later).
- [x] 🔧 CI on every push and pull request: `flutter analyze`, Dart tests, Kotlin unit tests.
- [x] 📚 Add doc comments to `FlutterRingtonePlatform` and its methods.
- [x] 📚 Publish the README screenshot row and refreshed badges to pub.dev.
- [x] 🔧 First release through the GitHub Actions workflow, to prove the automated pipeline.

## Milestone 2: reliability (done, ships in 1.0.2)

- [x] 🔧 Integration tests on Android emulators in CI across old and new API levels (24, 26, 28, 33, 36). API 24 (Android 7) is the oldest version current Flutter supports.
- [x] 🐞 Make `copyToStorage`, `getRingtones` and `playPreview` work without an attached activity (use the application context), for example on a background engine.
- [x] 🐞 Send ringtone `id` as a 64-bit value instead of truncating it to 32 bits.
- [x] 🐞 Keep the real file extension of copied sounds: the source file's own extension first, Android's `MimeTypeMap` for less common formats.
- [ ] 🐞 Check and document how picks of not-yet-downloaded sounds (e.g. Pixel sound packs on Android 16) behave with `copyToStorage`. The failure path (`copy_failed`, no partial file) is tested on emulators and documented; a check on a real Pixel is still open.

## Milestone 3: playback engine (done, ships in 1.1.0)

Previews move from Android's `Ringtone` class to `MediaPlayer`, which unlocks the items below.

- [x] ✨ `getDefault(type)`: read the device's current default ringtone, alarm or notification sound (URI and title), no permission needed.
- [x] ✨ Preview state: `isPreviewPlaying` and the `previewEvents` stream (started, paused, stopped, completed).
- [x] ✨ Looping preview (`loop: true` on `playPreview`, handy for alarm-style previews).
- [x] ✨ Pause, resume and seek (`pausePreview`, `resumePreview`, `seekPreview`), plus the `previewPositions` stream for progress bars.
- [x] ✨ Volume control on Android 8.1 and older (previews now play with `MediaPlayer`).
- [x] ✨ Play app assets (`asset:///…`) and files (e.g. the result of `copyToStorage`) with the same preview API.
- [x] ✨ Optional vibration with the preview (`vibrate`, `vibrationPattern`). Opt-in: the app adds the `VIBRATE` permission to its own manifest; the plugin declares none.

## Milestone 4: files and sound details

- [ ] ✨ Sound details: duration, MIME type and size for a URI, and optionally in `getRingtones` (off by default, as it is slower).
- [ ] ✨ Manage copied files: list, delete and clear files in `filesDir/ringtones/`.
- [ ] ✨ Choose where copies go: cache folder or a subfolder, plus export to a user-chosen place with the system "Save as" dialog.
- [ ] ✨ Pick any audio file from storage (system document picker) and copy it, for sounds that are not in the ringtone list.
- [ ] ✨ Shareable `content://` URI for a copied file (through a `FileProvider`), so it can be used as a notification channel sound or alarm sound.

## Milestone 5: picker widget

- [ ] ✨ Ready-made picker as a bottom sheet or full screen, built on `getRingtones` and previews: sections (alarms, ringtones, notifications), search, current choice pre-selected, preview on tap, stops on close, follows the app theme.
- [ ] ✨ Multi-select mode with an optional maximum (Android's own picker only allows one sound).

## Milestone 6: system integration

- [ ] ✨ Add a custom sound to the system sound list (`MediaStore`), so it appears in Android's picker and sound settings. No permission on Android 10+; opt-in storage permission on Android 9 and older.
- [ ] ✨ Set a sound as the device default ringtone, alarm or notification. Needs the `WRITE_SETTINGS` permission, so it is opt-in and documented separately.

## Milestone 7: iOS

iOS has no public API to list, pick or set system ringtones, so iOS support is built around sounds the app controls. See [iOS support plan](#ios-support-plan) below.

- [ ] ✨ Add the iOS platform (Swift Package Manager and CocoaPods, privacy manifest).
- [ ] ✨ Picker widget on iOS, listing sounds bundled with the app.
- [ ] ✨ Previews on iOS (`AVAudioPlayer`, audio session per usage), including looping, state, pause/seek and vibration.
- [ ] ✨ `copyToStorage` on iOS into `Library/Sounds`, so the sound can be used for local notifications.
- [ ] ✨ Pick an audio file from the Files app.
- [ ] 📚 Clear docs on what returns `null` / is unsupported on iOS (native picker, default sounds, system list).

## Milestone 8: API clean-up ⚠️

- [ ] ⚠️ Replace the `includeAlarms` / `includeRingtones` / `includeNotifications` flags with a single `Set<RingtoneType>`. The new form will be added and the flags deprecated in 1.x first.
- [ ] ⚠️ Typed errors (e.g. `RingtoneException` with a code) instead of raw `PlatformException`s.
- [ ] ⚠️ Raise the minimum Flutter / Dart / Android / iOS versions to match what CI tests.

---

## iOS support plan

What iOS allows, and how each part of the API maps to it:

| Android feature | iOS approach |
| --- | --- |
| System ringtone picker | Not available. The picker widget (Milestone 5) shows the app's bundled sounds instead. |
| List system sounds | Not available through a public API. Lists bundled sounds; reading system folders is avoided because it risks App Store rejection. |
| Preview | `AVAudioPlayer` with an `AVAudioSession` category chosen from the preview usage. |
| Copy to storage | Copies into `Library/Sounds`, the folder iOS reads custom notification sounds from (sounds there must be 30 seconds or shorter for notifications). |
| Pick a file | `UIDocumentPickerViewController` (Files app). |
| Default sound, set default, add to system list | Not available on iOS; these return `null` or throw `UnsupportedError`. |

## Considering (not planned yet)

- **Federated plugin layout** (separate `platform_interface` package), once a second platform ships.
- **Apple Music library picker** on iOS (`MPMediaPickerController`): songs, not ringtones, and protected songs cannot be copied.
