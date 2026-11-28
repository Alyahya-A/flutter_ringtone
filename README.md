# flutter_ringtone

[![Pub Version](https://img.shields.io/pub/v/flutter_ringtone?label=pub&logo=dart)](https://pub.dev/packages/flutter_ringtone) [![Pub Points](https://img.shields.io/pub/points/flutter_ringtone?cacheSeconds=3600)](https://pub.dev/packages/flutter_ringtone/score) [![Pub Likes](https://img.shields.io/pub/likes/flutter_ringtone?cacheSeconds=3600)](https://pub.dev/packages/flutter_ringtone/score) [![Pub Downloads](https://img.shields.io/pub/dm/flutter_ringtone?cacheSeconds=3600)](https://pub.dev/packages/flutter_ringtone/score) [![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE) [![Flutter](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2FAlyahya-A%2Fflutter_ringtone%2Fmain%2Fpubspec.yaml&query=%24.environment.flutter&label=Flutter&color=02569B&logo=flutter&cacheSeconds=3600)](https://flutter.dev) [![Dart](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2FAlyahya-A%2Fflutter_ringtone%2Fmain%2Fpubspec.yaml&query=%24.environment.sdk&label=Dart&color=0175C2&logo=dart&logoColor=white&cacheSeconds=3600)](https://dart.dev)

Android-focused Flutter plugin for the **system ringtone picker**, **copying** ringtones to app storage, **preview playback**, and **listing** system sounds for a custom UI. **No Gradle changes and no manifest permissions** are required for the default flows.

<p align="center">
  <img src="https://raw.githubusercontent.com/Alyahya-A/flutter_ringtone/main/screenshots/hero.webp" alt="flutter_ringtone overview" width="180">
  <img src="https://raw.githubusercontent.com/Alyahya-A/flutter_ringtone/main/screenshots/pick.webp" alt="Native ringtone picker on Pixel and Samsung with pick()" width="180">
  <img src="https://raw.githubusercontent.com/Alyahya-A/flutter_ringtone/main/screenshots/copy.webp" alt="Copy a ringtone to app storage with copyToStorage()" width="180">
  <img src="https://raw.githubusercontent.com/Alyahya-A/flutter_ringtone/main/screenshots/list.webp" alt="List system sounds with getRingtones()" width="180">
</p>

---

## Table of contents

- [Features](#features)
- [Platform support](#platform-support)
- [Requirements](#requirements)
- [Installation](#installation)
- [Quick start](#quick-start)
- [API reference](#api-reference)
  - [`FlutterRingtone.pick`](#flutterringtonepick)
  - [`FlutterRingtone.copyToStorage`](#flutterringtonecopytostorage)
  - [`FlutterRingtone.playPreview` / `stopPreview`](#flutterringtoneplaypreview--flutterringtonestoppreview)
  - [`FlutterRingtone.previewEvents` / `isPreviewPlaying`](#flutterringtonepreviewevents--flutterringtoneispreviewplaying)
  - [`FlutterRingtone.pausePreview` / `resumePreview` / `seekPreview` / `previewPositions`](#flutterringtonepausepreview--resumepreview--seekpreview--previewpositions)
  - [`FlutterRingtone.getRingtones`](#flutterringtonegetringtones)
  - [`FlutterRingtone.getDefault`](#flutterringtonegetdefault)
- [Data types](#data-types)
- [Error handling](#error-handling)
- [Other platforms](#other-platforms)
- [Testing](#testing)
- [Android implementation notes](#android-implementation-notes)
- [Example app](#example-app)
- [Roadmap](#roadmap)
- [Links](#links)
- [Author & license](#author--license)

---

## Features

| Capability | What it does |
| --- | --- |
| **Pick** | Opens Android’s native [`ACTION_RINGTONE_PICKER`](https://developer.android.com/reference/android/media/RingtoneManager#ACTION_RINGTONE_PICKER) UI. Returns a content `uri` and display `title`. |
| **Copy to storage** | Copies from a `content://` URI into the app’s **internal** files directory (`files/ringtones/`) so you get a regular file path (e.g. for other APIs that need a path). |
| **Preview** | Plays a ringtone by URI, an app asset (`asset:///...`) or a file with `MediaPlayer`; stops any previous preview first. Plays on the alarm volume by default (`usage`), with an optional volume that works on every Android version. |
| **Preview state** | `isPreviewPlaying()` and a `previewEvents` stream (started, paused, stopped, completed) to keep your UI in sync. |
| **Pause and seek** | `pausePreview`, `resumePreview`, `seekPreview`, and a `previewPositions` stream for progress bars. |
| **List** | Enumerates system ringtones (alarms / ringtones / notifications) for building your own list UI. Deduplicated by URI, sorted by title. |
| **Default sounds** | `getDefault` reads the device's current default ringtone, alarm or notification sound (uri and title). No permission needed. |

---

## Platform support

| Platform | Behavior |
| --- | --- |
| **Android** | Full implementation (picker, copy, preview, list). |
| **Others (iOS, web, desktop)** | Not supported. The plugin is not registered there, and calls return safely: see [Other platforms](#other-platforms). |

---

## Requirements

- **Dart SDK:** `^3.12.0` (see `pubspec.yaml`).
- **Flutter:** `>=3.44.0`. The Android build uses built-in Kotlin, so it works with AGP 9 apps. On Flutter 3.24 to 3.43, use version 1.0.0.
- **Android `minSdk`:** **21** (declared in the plugin’s `android/build.gradle.kts`).

---

## Installation

Add the package to `pubspec.yaml`:

```yaml
dependencies:
  flutter_ringtone: ^1.0.2
```

Run:

```bash
flutter pub get
```

No extra AndroidManifest entries or `MainActivity` edits are required for the documented APIs. Only the opt-in [vibration](#vibration) of previews needs the `VIBRATE` permission in your app's manifest.

---

## Quick start

```dart
import 'package:flutter_ringtone/flutter_ringtone.dart';

Future<void> demo() async {
  final result = await FlutterRingtone.pick(
    options: const RingtonePickerOptions(
      includeAlarms: true,
      includeRingtones: true,
    ),
  );
  if (result == null) return;

  print('${result.title} → ${result.uri}');

  final path = await FlutterRingtone.copyToStorage(
    result.uri,
    fileName: 'my_tone',
  );
  // path: app files dir, e.g. .../files/ringtones/my_tone.<ext>

  await FlutterRingtone.playPreview(result.uri, volume: 0.7);
  await Future<void>.delayed(const Duration(seconds: 2));
  await FlutterRingtone.stopPreview();
}
```

---

## API reference

All APIs live on the static class **`FlutterRingtone`** (`lib/flutter_ringtone.dart`). The method channel name is **`flutter_ringtone`**.

### `FlutterRingtone.pick`

```dart
static Future<RingtoneResult?> pick({
  RingtonePickerOptions options = const RingtonePickerOptions(),
  void Function(Object error, StackTrace stackTrace)? onError,
})
```

Opens the **native** ringtone picker.

|             |                                                                           |
| ----------- | ------------------------------------------------------------------------- |
| **Returns** | [`RingtoneResult`](#ringtoneresult) with `uri`, `title` and `isDefault` on success. |
| **`null`**  | User cancelled, failure (including devices without a ringtone picker), no activity, or **non-Android**. |

**`RingtonePickerOptions`** (see [Data types](#ringtonepickeroptions)) map to Android extras:

| Option                 | Default | Meaning                               |
| ---------------------- | ------- | ------------------------------------- |
| `includeAlarms`        | `true`  | Include alarm sounds in the picker.   |
| `includeRingtones`     | `true`  | Include ringtone sounds.              |
| `includeNotifications` | `false` | Include notification sounds.          |
| `hideSilent`           | `true`  | Hide the “Silent” entry when `true`.  |
| `hideDefault`          | `false` | Hide the “Default” entry when `true`. |
| `existingUri`          | `null`  | Content URI of the current choice; highlighted when the picker opens. |
| `title`                | `null`  | Title shown at the top of the picker. |

At least one of the three “include” types should be `true` in practice; if all are `false`, the native side still defaults to a sensible type mask (ringtones).

**Notes**

- Pick returns a **content URI** (`content://...`). For a **file path**, call [`copyToStorage`](#flutterringtonecopytostorage) afterward.
- On Android, the plugin uses `startActivityForResult` with a fixed request code and completes the Dart future when the activity returns. Starting a new `pick` while one is open completes the first with `null`.
- If a picked sound cannot be read (for example a Pixel sound pack that is not downloaded yet, or a file that was deleted), `copyToStorage` returns `null` and reports `PlatformException(code: 'copy_failed')` through `onError`. No partial file is left behind, so you can ask the user to try again or pick another sound.
- `pick` needs an open screen (an attached activity) and returns `null` without one. `copyToStorage`, `getRingtones` and `playPreview` also work without one, for example on a background engine.

---

### `FlutterRingtone.copyToStorage`

```dart
static Future<String?> copyToStorage(
  String uri, {
  String? fileName,
  void Function(Object error, StackTrace stackTrace)? onError,
})
```

|                |                                                                                                                        |
| -------------- | ---------------------------------------------------------------------------------------------------------------------- |
| **`uri`**      | Typically a `content://` string from [`pick`](#flutterringtonepick) or [`getRingtones`](#flutterringtonegetringtones). |
| **`fileName`** | Optional base name. A trailing audio extension (`alarm.mp3`) is dropped, since the real one comes from the MIME type. Names containing `/` or `\` are rejected. If omitted, a generated name is used. |
| **Returns**    | Absolute path under the app’s **internal** storage: `getFilesDir()/ringtones/<fileName>.<ext>`.                        |
| **`null`**     | Failure (the reason is passed to `onError`, and no partial file is left behind) or non-Android.                        |

The copy runs on a background thread, so large files do not block the UI. If the URI is the picker's *Default* entry (`isDefault: true`), the sound it currently points to is copied.

**Extension** is inferred from the content resolver MIME type (e.g. `audio/mpeg` → `.mp3`, OGG/M4A/WAV when detected; default `.mp3`).

---

### `FlutterRingtone.playPreview` / `FlutterRingtone.stopPreview`

```dart
static Future<void> playPreview(
  String uri, {
  double volume = 1.0,
  RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  bool loop = false,
  bool vibrate = false,
  List<Duration>? vibrationPattern,
})
static Future<void> stopPreview()
```

|  |  |
| --- | --- |
| **`uri`** | A content URI (from `pick` or `getRingtones`), `asset:///<key>` for an asset of the app with the key as in `pubspec.yaml` (`asset:///packages/<package>/<key>` for a package's asset), or a file path / `file://` URI such as the result of `copyToStorage`. |
| **`playPreview`** | Stops any previous preview, then plays the sound for `uri` with the audio **`usage`** (default **alarm**, so it follows the alarm volume slider). The future completes once the sound starts, or when it cannot be played. |
| **`volume`** | From `0.0` to `1.0`, relative to the device volume of the `usage` stream. Works on every Android version (`MediaPlayer.setVolume`). A sound the app cannot open itself (for example a custom ringtone in shared storage) is played by the system `Ringtone` instead, where `volume` needs Android 9 (API 28) or newer. |
| **`loop`** | When `true`, the sound plays again from the start until `stopPreview` or a new preview ends it, and never reports `completed`. Handy for alarm-style previews. Default `false`. |
| **`vibrate`** | When `true`, the phone vibrates while the sound plays, and stops when the preview pauses, stops or completes. Needs the `VIBRATE` permission in **your app's** manifest (see [Vibration](#vibration)); without it, `vibrate` is silently ignored. Default `false`. |
| **`vibrationPattern`** | Wait, vibrate, wait, vibrate, ... repeated while the sound plays. Default `RingtonePreviewOptions.defaultVibrationPattern` (vibrate 800 ms, pause 800 ms). |
| **`stopPreview`** | Stops the current preview. The Android plugin also stops playback when the activity is detached. |
| **Other platforms** | No-ops. |

#### Vibration

The plugin does not declare any permission, so vibration is opt-in. To use `vibrate: true`, add the `VIBRATE` permission to your app's `android/app/src/main/AndroidManifest.xml` (it is a normal permission: no runtime prompt):

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.VIBRATE" />
    <application ...>
```

The plugin checks for it each time a preview starts. Without it, `vibrate` is ignored and the sound plays as usual, so the same code works in apps with and without the permission. The vibration uses the preview's `usage`, so it follows the matching system setting (for example alarm vibration), and phones without a vibrator ignore it.

```dart
await FlutterRingtone.playPreview(
  alarmUri,
  loop: true,
  vibrate: true,
  vibrationPattern: const [
    Duration.zero,
    Duration(milliseconds: 500),
    Duration(milliseconds: 300),
  ],
);
```

---

### `FlutterRingtone.previewEvents` / `FlutterRingtone.isPreviewPlaying`

```dart
static Stream<RingtonePreviewEvent> get previewEvents
static Future<bool> isPreviewPlaying()
```

|  |  |
| --- | --- |
| **`previewEvents`** | A broadcast stream of [`RingtonePreviewEvent`](#ringtonepreviewevent)s: the new [`RingtonePreviewState`](#ringtonepreviewstate) and the `uri` the preview was started with. |
| **`isPreviewPlaying`** | `true` from the moment a preview starts until it pauses, stops or completes. |
| **Other platforms** | `previewEvents` is empty and `isPreviewPlaying` returns `false`. |

| State | Sent when |
| --- | --- |
| `started` | The sound starts playing, or plays again after `resumePreview`. |
| `paused` | `pausePreview` paused it. |
| `stopped` | `stopPreview`, a new `playPreview` or a playback error ends the preview early. A new preview reports `stopped` for the old one before its own `started`. |
| `completed` | The sound played to the end (never sent for a looping preview). |

A preview that cannot be played at all sends no event.

```dart
final sub = FlutterRingtone.previewEvents.listen((event) {
  setState(() => playingUri =
      event.state == RingtonePreviewState.started ? event.uri : null);
});
// In dispose(): sub.cancel();
```

---

### `FlutterRingtone.pausePreview` / `resumePreview` / `seekPreview` / `previewPositions`

```dart
static Future<void> pausePreview()
static Future<void> resumePreview()
static Future<void> seekPreview(Duration position)
static Stream<RingtonePreviewPosition> get previewPositions
```

|  |  |
| --- | --- |
| **`pausePreview`** | Pauses the playing preview and keeps its position. Sends `paused`. Does nothing when nothing plays. |
| **`resumePreview`** | Goes on from where the preview was paused. Sends `started`. |
| **`seekPreview`** | Moves the preview to `position` from the start, while it plays or is paused. Negative positions count as zero. Right after `playPreview`, before the sound starts, the seek applies when it starts. |
| **`previewPositions`** | A broadcast stream of [`RingtonePreviewPosition`](#ringtonepreviewposition)s while someone listens: about 5 times a second while a preview plays, and once when it starts, pauses or resumes, and after each seek. |
| **Other platforms** | No-ops; `previewPositions` is empty. |

Sounds the app cannot open itself are played by the system `Ringtone` fallback (see [`playPreview`](#flutterringtoneplaypreview--flutterringtonestoppreview)): they cannot pause or seek, and send no positions.

```dart
FlutterRingtone.previewPositions.listen((p) {
  final total = p.duration?.inMilliseconds ?? 0;
  setState(() => progress = total == 0 ? 0 : p.position.inMilliseconds / total);
});

await FlutterRingtone.pausePreview();
await FlutterRingtone.seekPreview(const Duration(seconds: 2));
await FlutterRingtone.resumePreview();
```

---

### `FlutterRingtone.getRingtones`

```dart
static Future<List<RingtoneItem>> getRingtones({
  bool alarms = true,
  bool ringtones = true,
  bool notifications = false,
})
```

Returns a list of [`RingtoneItem`](#ringtoneitem) entries from `RingtoneManager`:

- **Filtered** by the three boolean flags (same idea as the picker’s type mask).
- **Deduplicated** by URI.
- **Sorted** alphabetically by `title`.
- **`id`** comes from the provider cursor (`RingtoneManager` / `MediaStore`-style `_ID` column).

On error or on other platforms, returns an **empty list** (not an exception from the method channel layer).

---

### `FlutterRingtone.getDefault`

```dart
static Future<RingtoneResult?> getDefault(RingtoneType type)
```

|  |  |
| --- | --- |
| **`type`** | [`RingtoneType`](#ringtonetype): `alarm`, `ringtone` or `notification`. |
| **Returns** | [`RingtoneResult`](#ringtoneresult) with the `uri` and `title` of the sound set in the phone's sound settings. The uri points at the sound itself (for example `content://media/internal/audio/media/42`), not at the picker's *Default* entry, so `isDefault` is `false`. |
| **`null`** | The default is set to silent, failure, or **non-Android**. |

No permission is needed: it reads `RingtoneManager.getActualDefaultRingtoneUri` off the main thread. Use the result as `existingUri` for `pick`, or with `playPreview` and `copyToStorage`.

```dart
final alarm = await FlutterRingtone.getDefault(RingtoneType.alarm);
if (alarm != null) print('Default alarm: ${alarm.title}');
```

---

## Data types

### `RingtoneResult`

Returned by [`pick`](#flutterringtonepick) and [`getDefault`](#flutterringtonegetdefault).

| Field   | Type     | Description                              |
| ------- | -------- | ---------------------------------------- |
| `uri`   | `String` | Content URI string.                      |
| `title` | `String` | Display name shown in the picker result. |
| `isDefault` | `bool` | `true` when the user picked the *Default* entry, which follows the system default sound. |

### `RingtoneItem`

Returned by [`getRingtones`](#flutterringtonegetringtones).

| Field   | Type     | Description                    |
| ------- | -------- | ------------------------------ |
| `id`    | `int`    | Row id from the system cursor. |
| `uri`   | `String` | Content URI.                   |
| `title` | `String` | Display name.                  |

### `RingtoneType`

Used by [`getDefault`](#flutterringtonegetdefault): `alarm`, `ringtone` or `notification`.

### `RingtonePickerOptions`

Used by [`pick`](#flutterringtonepick). All fields are documented in the [pick](#flutterringtonepick) table above.

### `RingtonePreviewEvent`

Sent by [`previewEvents`](#flutterringtonepreviewevents--flutterringtoneispreviewplaying).

| Field   | Type                    | Description                          |
| ------- | ----------------------- | ------------------------------------ |
| `state` | `RingtonePreviewState`  | The new state.                       |
| `uri`   | `String`                | The uri the preview was started with. |

### `RingtonePreviewState`

`started`, `paused`, `stopped` or `completed`; see [`previewEvents`](#flutterringtonepreviewevents--flutterringtoneispreviewplaying).

### `RingtonePreviewPosition`

Sent by [`previewPositions`](#flutterringtonepausepreview--resumepreview--seekpreview--previewpositions).

| Field      | Type        | Description                                  |
| ---------- | ----------- | -------------------------------------------- |
| `uri`      | `String`    | The uri the preview was started with.        |
| `position` | `Duration`  | Time from the start of the sound.            |
| `duration` | `Duration?` | Length of the sound, `null` when not known.  |

### `RingtonePreviewOptions`

The options of a preview (`volume`, `usage`, `loop`, `vibrate`, `vibrationPattern`), passed to `FlutterRingtonePlatform.playPreviewWithOptions`. Apps use the named arguments of [`playPreview`](#flutterringtoneplaypreview--flutterringtonestoppreview) instead; this class matters only for custom platform implementations.

### `RingtonePreviewUsage`

Used by [`playPreview`](#flutterringtoneplaypreview--flutterringtonestoppreview): `alarm` (default), `ringtone`, `notification` or `media`: the volume slider the preview follows.

---

## Error handling

- **`pick`** and **`copyToStorage`** accept an optional **`onError`** callback. Channel or deserialization errors are passed there; the future still completes with **`null`**.
- **`playPreview`**, **`stopPreview`**, **`pausePreview`**, **`resumePreview`**, **`seekPreview`** and **`isPreviewPlaying`** swallow errors on unsupported platforms.
- **`getRingtones`** returns **`[]`** on failure, and **`getDefault`** returns **`null`**.

Use `onError` for logging or analytics; use **`null` / empty list** for control flow.

---

## Other platforms

The plugin implements Android only. On iOS, web and desktop it is not registered, so the method channel has no handler; the Dart API catches that and returns safely:

| API                           | Other platforms |
| ----------------------------- | --------------- |
| `pick`                        | `null`          |
| `copyToStorage`               | `null`          |
| `playPreview` / `stopPreview` | No-op           |
| `previewEvents`               | Empty stream    |
| `pausePreview` / `resumePreview` / `seekPreview` | No-op |
| `previewPositions`            | Empty stream    |
| `isPreviewPlaying`            | `false`         |
| `getRingtones`                | `[]`            |
| `getDefault`                  | `null`          |

For sound picking on iOS, use a different package or platform channel.

---

## Testing

Swap in a fake platform for unit tests. Mix in `MockPlatformInterfaceMixin` (from `plugin_platform_interface`) so the token check accepts it:

```dart
import 'package:flutter_ringtone/flutter_ringtone.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class FakeRingtonePlatform extends Fake
    with MockPlatformInterfaceMixin
    implements FlutterRingtonePlatform {
  // override the methods your test uses
}

void main() {
  setUp(() => FlutterRingtonePlatform.instance = FakeRingtonePlatform());
}
```

`FlutterRingtone.playPreview` calls the platform's `playPreview` when only `volume` and `usage` are set, and `playPreviewWithOptions` (with a `RingtonePreviewOptions`) when a newer option such as `loop` is used. Override both in a fake that checks previews.

The default implementation is `MethodChannelFlutterRingtone` (`lib/src/flutter_ringtone_method_channel.dart`). See `test/flutter_ringtone_method_channel_test.dart` in this repo.

---

## Android implementation notes

- **Picker:** `Intent(RingtoneManager.ACTION_RINGTONE_PICKER)` with extras derived from [`RingtonePickerOptions`](#ringtonepickeroptions).
- **Copy:** `ContentResolver.openInputStream(uri)` → `filesDir/ringtones/`.
- **Preview:** `MediaPlayer` with `AudioAttributes` for the `usage`. The sound is opened on a background thread. Sounds the app cannot open itself fall back to the system `Ringtone`. The preview stops when the activity is detached. State changes go to Dart through the event channel `flutter_ringtone/preview_events`; for the system `Ringtone` fallback, which has no completion callback, the plugin checks `Ringtone.isPlaying` every 250 ms. Assets are read straight from the APK (audio files are stored uncompressed); a compressed asset is copied to `cacheDir/flutter_ringtone_assets/` first. Assets and files that cannot be opened play nothing (no system `Ringtone` fallback). Looping uses `MediaPlayer.setLooping`; the fallback restarts the sound when it ends. Positions go through the event channel `flutter_ringtone/preview_position`, only while Dart listens.
- **List:** `RingtoneManager` cursor.
- **Vibration:** `Vibrator` (`VibratorManager` on Android 12+) with a repeating waveform. The plugin's manifest is empty; it checks at runtime whether the app holds `VIBRATE`.
- **Permissions:** Standard picker and reading system ringtones do not require extra manifest permissions for the flows above. If you use URIs or paths in ways that need storage permissions on older devices, that is **your app’s** policy, not this plugin’s default.

---

## Example app

The **`example/`** directory is a small Flutter app that demonstrates pick, copy, preview, and listing. From the package root:

```bash
cd example
flutter run
```

---

## Roadmap

Planned fixes and features, grouped into milestones, are in [ROADMAP.md](https://github.com/Alyahya-A/flutter_ringtone/blob/main/ROADMAP.md). Requests are welcome in the [issue tracker](https://github.com/alyahya-a/flutter_ringtone/issues).

---

## Links

- **pub.dev (package):** [pub.dev/packages/flutter_ringtone](https://pub.dev/packages/flutter_ringtone)
- **pub.dev (score / metrics):** [pub.dev/packages/flutter_ringtone/score](https://pub.dev/packages/flutter_ringtone/score)
- **API reference (dartdoc):** [pub.dev/documentation/flutter_ringtone](https://pub.dev/documentation/flutter_ringtone/latest/)
- **Repository:** [github.com/alyahya-a/flutter_ringtone](https://github.com/alyahya-a/flutter_ringtone)
- **Issue tracker:** [github.com/alyahya-a/flutter_ringtone/issues](https://github.com/alyahya-a/flutter_ringtone/issues)

---

## Author & license

**Author:** [Abdulrahman Alyahya](https://alyahya.dev)

**License:** MIT. See [LICENSE](LICENSE).
