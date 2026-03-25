# flutter_ringtone

Android-only Flutter plugin for native ringtone picker, copy to storage, preview, and list. No setup, no permissions required.

## Features

- **Pick** — Open the Android native ringtone picker
- **Copy to storage** — Copy a ringtone from content URI to app files directory
- **Preview** — Play and stop ringtone preview
- **List** — Get system ringtones for custom UI

## Platform Support

| Platform | Support |
|----------|---------|
| Android | Full support |
| iOS     | Returns `null`/`[]` (stub) |

## Installation

Add to your `pubspec.yaml`:

```yaml
dependencies:
  flutter_ringtone: ^1.0.0
```

Run `flutter pub get`.

## Usage

### Pick a ringtone

```dart
final result = await FlutterRingtone.pick(
  options: const RingtonePickerOptions(
    includeAlarms: true,
    includeRingtones: true,
  ),
);
if (result != null) {
  print('${result.title} -> ${result.uri}');
}
```

### Copy to app storage

```dart
if (result != null) {
  final path = await FlutterRingtone.copyToStorage(
    result.uri,
    fileName: 'my_ringtone',
  );
  if (path != null) {
    // Use path with AlarmManager, AudioPlayer, etc.
  }
}
```

### Preview

```dart
await FlutterRingtone.playPreview(uri, volume: 0.5);
// ... later ...
await FlutterRingtone.stopPreview();
```

### List ringtones for custom UI

```dart
final items = await FlutterRingtone.getRingtones(
  alarms: true,
  ringtones: true,
);
for (final item in items) {
  // Build ListTile, show preview on tap, etc.
}
```

## No Setup Required

- No MainActivity changes
- No permissions in AndroidManifest
- Works out of the box

## Author

[Abdulrahman Alyahya](https://alyahya.dev)

## License

MIT — see [LICENSE](LICENSE).
