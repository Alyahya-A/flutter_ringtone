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

  testWidgets('previewEvents and isPreviewPlaying follow start and stop',
      (WidgetTester tester) async {
    final uri = (await FlutterRingtone.getRingtones()).first.uri;
    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);

    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(() => events.isNotEmpty);
    expect(
      events.first,
      RingtonePreviewEvent(state: RingtonePreviewState.started, uri: uri),
    );
    expect(await FlutterRingtone.isPreviewPlaying(), isTrue);

    await FlutterRingtone.stopPreview();
    await _waitFor(() => events.length >= 2);
    expect(
      events[1],
      RingtonePreviewEvent(state: RingtonePreviewState.stopped, uri: uri),
    );
    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);
    await sub.cancel();
  });

  testWidgets('a new preview reports stopped for the old one first',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    final first = items.first.uri;
    final second = items.last.uri;
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(first, volume: 0.1)
        .timeout(_previewTimeout);
    await FlutterRingtone.playPreview(second, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(() => events.length >= 3);
    expect(events.take(3).toList(), [
      RingtonePreviewEvent(state: RingtonePreviewState.started, uri: first),
      RingtonePreviewEvent(state: RingtonePreviewState.stopped, uri: first),
      RingtonePreviewEvent(state: RingtonePreviewState.started, uri: second),
    ]);
    await FlutterRingtone.stopPreview();
    await sub.cancel();
  });

  // Notification sounds are a few seconds long.
  testWidgets('previewEvents reports a sound that plays to the end',
      (WidgetTester tester) async {
    final sounds = await FlutterRingtone.getRingtones(
      alarms: false,
      ringtones: false,
      notifications: true,
    );
    expect(sounds, isNotEmpty);
    final uri = sounds.first.uri;
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(
      () => events.any((e) => e.state == RingtonePreviewState.completed),
      timeout: const Duration(seconds: 40),
    );
    expect(
      events.last,
      RingtonePreviewEvent(state: RingtonePreviewState.completed, uri: uri),
    );
    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);
    await sub.cancel();
  });

  // Plays a notification sound once to measure it, then with loop: it must
  // still play well after its own length, and never report completed.
  testWidgets('a looping preview keeps playing until stopped',
      (WidgetTester tester) async {
    final sounds = await FlutterRingtone.getRingtones(
      alarms: false,
      ringtones: false,
      notifications: true,
    );
    final uri = sounds.first.uri;
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    final once = Stopwatch()..start();
    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(
      () => events.any((e) => e.state == RingtonePreviewState.completed),
      timeout: const Duration(seconds: 40),
    );
    final length = once.elapsed;
    events.clear();

    await FlutterRingtone.playPreview(uri, volume: 0.1, loop: true)
        .timeout(_previewTimeout);
    await Future<void>.delayed(length * 2 + const Duration(seconds: 2));
    expect(await FlutterRingtone.isPreviewPlaying(), isTrue);
    expect(
      events.map((e) => e.state),
      [RingtonePreviewState.started],
    );

    await FlutterRingtone.stopPreview();
    await _waitFor(() => events.length >= 2);
    expect(events.last.state, RingtonePreviewState.stopped);
    await sub.cancel();
  });

  testWidgets('previewPositions advance while a preview plays',
      (WidgetTester tester) async {
    final uri = (await FlutterRingtone.getRingtones()).first.uri;
    final positions = <RingtonePreviewPosition>[];
    final sub = FlutterRingtone.previewPositions.listen(positions.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await Future<void>.delayed(const Duration(milliseconds: 1500));
    await FlutterRingtone.stopPreview();
    await sub.cancel();

    expect(positions.length, greaterThanOrEqualTo(3));
    expect(positions.every((p) => p.uri == uri), isTrue);
    expect(positions.last.position, greaterThan(positions.first.position));
    expect(positions.first.duration, isNotNull);
  });

  testWidgets('pausePreview holds the position and resumePreview goes on',
      (WidgetTester tester) async {
    final uri = (await FlutterRingtone.getRingtones()).first.uri;
    final events = <RingtonePreviewEvent>[];
    final positions = <RingtonePreviewPosition>[];
    final eventSub = FlutterRingtone.previewEvents.listen(events.add);
    final positionSub = FlutterRingtone.previewPositions.listen(positions.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await Future<void>.delayed(const Duration(milliseconds: 600));
    await FlutterRingtone.pausePreview();
    await _waitFor(
      () => events.any((e) => e.state == RingtonePreviewState.paused),
    );
    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);
    await Future<void>.delayed(const Duration(milliseconds: 300));
    final pausedAt = positions.last.position;
    final countWhilePaused = positions.length;
    await Future<void>.delayed(const Duration(seconds: 1));
    // No ticks while paused.
    expect(positions.length, countWhilePaused);

    await FlutterRingtone.resumePreview();
    await _waitFor(() => events.last.state == RingtonePreviewState.started);
    expect(await FlutterRingtone.isPreviewPlaying(), isTrue);
    await _waitFor(() => positions.last.position > pausedAt);
    // It went on from the paused position, not from the start.
    expect(
      positions.last.position,
      lessThan(pausedAt + const Duration(seconds: 2)),
    );

    await FlutterRingtone.stopPreview();
    expect(
      events.map((e) => e.state),
      containsAllInOrder([
        RingtonePreviewState.started,
        RingtonePreviewState.paused,
        RingtonePreviewState.started,
      ]),
    );
    await eventSub.cancel();
    await positionSub.cancel();
  });

  testWidgets('seekPreview moves the position', (WidgetTester tester) async {
    final uri = (await FlutterRingtone.getRingtones()).first.uri;
    final positions = <RingtonePreviewPosition>[];
    final sub = FlutterRingtone.previewPositions.listen(positions.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(() => positions.isNotEmpty);
    final duration = positions.first.duration!;
    final target = duration * 0.6;
    await FlutterRingtone.seekPreview(target);
    await _waitFor(
      () => positions.last.position >=
          target - const Duration(milliseconds: 300),
    );
    await FlutterRingtone.stopPreview();
    await sub.cancel();
  });

  // example/assets/sounds/beep.wav is 1.5 seconds long.
  testWidgets('playPreview plays an app asset to the end',
      (WidgetTester tester) async {
    const uri = 'asset:///assets/sounds/beep.wav';
    final events = <RingtonePreviewEvent>[];
    final positions = <RingtonePreviewPosition>[];
    final eventSub = FlutterRingtone.previewEvents.listen(events.add);
    final positionSub = FlutterRingtone.previewPositions.listen(positions.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(
      () => events.any((e) => e.state == RingtonePreviewState.completed),
    );
    expect(events.map((e) => e.state), [
      RingtonePreviewState.started,
      RingtonePreviewState.completed,
    ]);
    expect(events.every((e) => e.uri == uri), isTrue);
    final duration = positions.first.duration!;
    expect(duration.inMilliseconds, closeTo(1500, 150));
    await eventSub.cancel();
    await positionSub.cancel();
  });

  // The same sound under a name the build may compress: it is then copied
  // to the cache folder before playing.
  testWidgets('playPreview plays an asset the build compressed',
      (WidgetTester tester) async {
    const uri = 'asset:///assets/sounds/beep_wav.bin';
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(() => events.isNotEmpty);
    expect(
      events.first,
      const RingtonePreviewEvent(
        state: RingtonePreviewState.started,
        uri: uri,
      ),
    );
    await FlutterRingtone.stopPreview();
    await sub.cancel();
  });

  // Unlike a missing content uri, a missing asset must not fall back to the
  // system Ringtone, which would play Android's fallback ring.
  testWidgets('a missing asset plays nothing', (WidgetTester tester) async {
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview('asset:///assets/sounds/missing.wav')
        .timeout(_previewTimeout);
    await Future<void>.delayed(const Duration(seconds: 1));
    expect(events, isEmpty);
    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);
    await sub.cancel();
  });

  testWidgets('playPreview plays the file copyToStorage wrote',
      (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones();
    final path = await FlutterRingtone.copyToStorage(
      items.first.uri,
      fileName: 'integration_test_preview',
    );
    expect(path, isNotNull);
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    for (final uri in [path!, Uri.file(path).toString()]) {
      events.clear();
      await FlutterRingtone.playPreview(uri, volume: 0.1)
          .timeout(_previewTimeout);
      await _waitFor(() => events.isNotEmpty);
      expect(
        events.first,
        RingtonePreviewEvent(state: RingtonePreviewState.started, uri: uri),
      );
      await FlutterRingtone.stopPreview();
    }
    await sub.cancel();
    File(path).deleteSync();
  });

  testWidgets('a missing file plays nothing', (WidgetTester tester) async {
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview('/data/local/tmp/no_such_sound.ogg')
        .timeout(_previewTimeout);
    await Future<void>.delayed(const Duration(seconds: 1));
    expect(events, isEmpty);
    await sub.cancel();
  });

  // Emulator images set a default ringtone, notification and alarm sound.
  testWidgets('getDefault returns the sound each default points to',
      (WidgetTester tester) async {
    for (final type in RingtoneType.values) {
      final sound = await FlutterRingtone.getDefault(type);
      expect(sound, isNotNull, reason: '$type');
      expect(sound!.uri, startsWith('content://'), reason: '$type');
      // The sound itself, not the Default alias in content://settings.
      expect(sound.uri, isNot(startsWith('content://settings/')));
      expect(sound.title, isNotEmpty, reason: '$type');
      expect(sound.isDefault, isFalse);
    }
  });

  testWidgets('the default alarm can be previewed and copied',
      (WidgetTester tester) async {
    final alarm = await FlutterRingtone.getDefault(RingtoneType.alarm);
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));
    await FlutterRingtone.playPreview(alarm!.uri, volume: 0.1)
        .timeout(_previewTimeout);
    await _waitFor(() => events.isNotEmpty);
    expect(events.first.state, RingtonePreviewState.started);
    await FlutterRingtone.stopPreview();
    await sub.cancel();

    final path = await FlutterRingtone.copyToStorage(
      alarm.uri,
      fileName: 'integration_test_default_alarm',
    );
    expect(path, isNotNull);
    expect(File(path!).lengthSync(), greaterThan(0));
    File(path).deleteSync();
  });

  // The example app declares VIBRATE. The vibration itself cannot be checked
  // here: the preview must play, stop and complete as usual.
  testWidgets('a vibrating preview plays, pauses and stops as usual',
      (WidgetTester tester) async {
    final uri = (await FlutterRingtone.getRingtones()).first.uri;
    final events = <RingtonePreviewEvent>[];
    final sub = FlutterRingtone.previewEvents.listen(events.add);
    await Future<void>.delayed(const Duration(milliseconds: 200));

    await FlutterRingtone.playPreview(uri, volume: 0.1, vibrate: true)
        .timeout(_previewTimeout);
    await FlutterRingtone.pausePreview();
    await FlutterRingtone.resumePreview();
    await FlutterRingtone.stopPreview();
    await FlutterRingtone.playPreview(
      'asset:///assets/sounds/beep.wav',
      volume: 0.1,
      vibrate: true,
      vibrationPattern: const [
        Duration.zero,
        Duration(milliseconds: 100),
        Duration(milliseconds: 100),
      ],
    ).timeout(_previewTimeout);
    await _waitFor(
      () => events.any((e) => e.state == RingtonePreviewState.completed),
    );
    expect(events.map((e) => e.state), [
      RingtonePreviewState.started,
      RingtonePreviewState.paused,
      RingtonePreviewState.started,
      RingtonePreviewState.stopped,
      RingtonePreviewState.started,
      RingtonePreviewState.completed,
    ]);
    await sub.cancel();
  });
}

// A preview future must always complete; a hang fails the test instead.
const _previewTimeout = Duration(seconds: 15);

// Waits until [done] is true, checking every 100 ms; fails after [timeout].
Future<void> _waitFor(
  bool Function() done, {
  Duration timeout = const Duration(seconds: 10),
}) async {
  final end = DateTime.now().add(timeout);
  while (!done()) {
    if (DateTime.now().isAfter(end)) {
      fail('Timed out after $timeout');
    }
    await Future<void>.delayed(const Duration(milliseconds: 100));
  }
}
