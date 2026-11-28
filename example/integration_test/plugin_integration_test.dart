// Integration test for flutter_ringtone plugin.
//
// Run on an Android device or emulator:
//   cd example && flutter test integration_test
// On other platforms the plugin is not registered: pick/copy return null and
// getRingtones returns [].

import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';

import 'package:flutter_ringtone/flutter_ringtone.dart';

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets('getRingtones lists system sounds', (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones(
      alarms: true,
      ringtones: true,
    );
    expect(items, isNotEmpty);
    expect(items.first.uri, startsWith('content://'));
    expect(items.first.title, isNotEmpty);
  });

  testWidgets('copyToStorage copies a system sound to a file',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    expect(items, isNotEmpty);

    Object? error;
    final path = await FlutterRingtone.copyToStorage(
      items.first.uri,
      fileName: 'integration_test_copy',
      onError: (e, _) => error = e,
    );
    expect(error, isNull);
    expect(path, isNotNull);

    final file = File(path!);
    expect(file.existsSync(), isTrue);
    expect(file.lengthSync(), greaterThan(0));
    final name = file.uri.pathSegments.last;
    expect(name, startsWith('integration_test_copy.'));
    // The copy keeps the source file's extension: stock images ship .ogg
    // sounds, which MimeTypeMap alone would name .oga on Android 16.
    expect(name.split('.').last, 'ogg');
    file.deleteSync();
  });

  testWidgets('copyToStorage rejects a path as file name',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    Object? error;
    final path = await FlutterRingtone.copyToStorage(
      items.first.uri,
      fileName: '../escape',
      onError: (e, _) => error = e,
    );
    expect(path, isNull);
    expect(error, isNotNull);
  });

  // A sound that cannot be read, like a Pixel sound pack that is not
  // downloaded yet: the copy fails through onError and leaves no file.
  testWidgets('copyToStorage reports a sound it cannot read',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    final probe = await FlutterRingtone.copyToStorage(
      items.first.uri,
      fileName: 'integration_test_probe',
    );
    final dir = File(probe!).parent;
    File(probe).deleteSync();

    Object? error;
    final path = await FlutterRingtone.copyToStorage(
      'content://media/internal/audio/media/999999999',
      fileName: 'integration_test_missing',
      onError: (e, _) => error = e,
    );
    expect(path, isNull);
    expect(
      error,
      isA<PlatformException>().having((e) => e.code, 'code', 'copy_failed'),
    );
    final leftovers = dir
        .listSync()
        .where((f) => f.path.contains('integration_test_missing'));
    expect(leftovers, isEmpty);
  });

  testWidgets('playPreview and stopPreview complete',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    await FlutterRingtone.playPreview(items.first.uri, volume: 0.1)
        .timeout(_previewTimeout);
    await Future<void>.delayed(const Duration(milliseconds: 500));
    await FlutterRingtone.stopPreview();
  });

  // MediaPlayer applies the volume on every version, Android 7 included.
  testWidgets('playPreview plays with every usage and volume',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    for (final usage in RingtonePreviewUsage.values) {
      for (final volume in [0.0, 0.5, 1.0]) {
        await FlutterRingtone.playPreview(
          items.first.uri,
          volume: volume,
          usage: usage,
        ).timeout(_previewTimeout);
      }
    }
    await FlutterRingtone.stopPreview();
  });

  testWidgets('playPreview plays the Default entry',
      (WidgetTester tester) async {
    await FlutterRingtone.playPreview(
      'content://settings/system/alarm_alert',
      volume: 0.1,
    ).timeout(_previewTimeout);
    await FlutterRingtone.stopPreview();
  });

  testWidgets('playPreview completes for a sound that does not exist',
      (WidgetTester tester) async {
    await FlutterRingtone.playPreview(
      'content://media/internal/audio/media/999999999',
    ).timeout(_previewTimeout);
    await FlutterRingtone.stopPreview();
  });

  testWidgets('a new preview replaces the one still starting',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    final first = FlutterRingtone.playPreview(items.first.uri, volume: 0.1);
    final second = FlutterRingtone.playPreview(items.last.uri, volume: 0.1);
    await Future.wait([first, second]).timeout(_previewTimeout);
    await FlutterRingtone.stopPreview();
  });
}

// A preview future must always complete; a hang fails the test instead.
const _previewTimeout = Duration(seconds: 15);
