// Integration test for flutter_ringtone plugin.
//
// Run on an Android device or emulator:
//   cd example && flutter test integration_test
// On other platforms the plugin is not registered: pick/copy return null and
// getRingtones returns [].

import 'dart:io';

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

  testWidgets('playPreview and stopPreview complete',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    await FlutterRingtone.playPreview(items.first.uri, volume: 0.1);
    await Future<void>.delayed(const Duration(milliseconds: 500));
    await FlutterRingtone.stopPreview();
  });
}
