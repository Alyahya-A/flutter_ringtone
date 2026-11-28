# flutter_ringtone example

A one-screen Android app that exercises every `flutter_ringtone` API: pick, copy to storage, preview and list. See [`lib/main.dart`](lib/main.dart) for the full demo.

```dart
import 'package:flutter_ringtone/flutter_ringtone.dart';

Future<void> pickAndSave() async {
  final picked = await FlutterRingtone.pick(
    options: const RingtonePickerOptions(title: 'Alarm sound'),
  );
  if (picked == null) return; // cancelled

  final path = await FlutterRingtone.copyToStorage(picked.uri, fileName: 'alarm');
  print('${picked.title} saved to $path');

  await FlutterRingtone.playPreview(picked.uri, volume: 0.5);
}

Future<void> listSounds() async {
  final items = await FlutterRingtone.getRingtones(alarms: true, ringtones: true);
  for (final item in items) {
    print('${item.title}: ${item.uri}');
  }
}
```

Run it on an Android device or emulator:

```bash
flutter run
```
