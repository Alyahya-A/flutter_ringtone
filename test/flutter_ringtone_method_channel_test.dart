import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_ringtone/src/flutter_ringtone_method_channel.dart';
import 'package:flutter_ringtone/src/types.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  final MethodChannelFlutterRingtone platform = MethodChannelFlutterRingtone();
  const MethodChannel channel = MethodChannel('flutter_ringtone');
  final calls = <MethodCall>[];
  Object? Function(MethodCall call)? respond;

  setUp(() {
    calls.clear();
    respond = null;
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, (MethodCall methodCall) async {
      calls.add(methodCall);
      final custom = respond;
      if (custom != null) return custom(methodCall);
      switch (methodCall.method) {
        case 'pickRingtone':
          return <String, Object>{
            'uri': 'content://test',
            'title': 'Test',
            'isDefault': false,
          };
        case 'copyRingtoneToStorage':
          return '/data/ringtones/test.mp3';
        case 'getRingtones':
          return <Map<String, Object>>[];
        default:
          return null;
      }
    });
  });

  tearDown(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, null);
  });

  group('pick', () {
    test('returns uri, title and isDefault', () async {
      final result = await platform.pick();
      expect(
        result,
        const RingtoneResult(uri: 'content://test', title: 'Test'),
      );
    });

    test('reports the Default entry', () async {
      respond = (_) => <String, Object>{
            'uri': 'content://settings/system/alarm_alert',
            'title': 'Default (Cesium)',
            'isDefault': true,
          };
      final result = await platform.pick();
      expect(result!.isDefault, isTrue);
    });

    test('treats a missing isDefault as false', () async {
      respond = (_) => <String, Object>{'uri': 'content://x', 'title': 'X'};
      final result = await platform.pick();
      expect(result!.isDefault, isFalse);
    });

    test('forwards every picker option', () async {
      await platform.pick(
        options: const RingtonePickerOptions(
          includeNotifications: true,
          hideDefault: true,
          existingUri: 'content://current',
          title: 'Alarm sound',
        ),
      );
      expect(calls.single.method, 'pickRingtone');
      expect(calls.single.arguments, <String, Object?>{
        'includeAlarms': true,
        'includeRingtones': true,
        'includeNotifications': true,
        'hideSilent': true,
        'hideDefault': true,
        'existingUri': 'content://current',
        'title': 'Alarm sound',
      });
    });

    test('returns null when the user cancels', () async {
      respond = (_) => null;
      expect(await platform.pick(), isNull);
    });

    test('passes channel errors to onError and returns null', () async {
      respond = (_) => throw PlatformException(code: 'boom');
      Object? reported;
      final result = await platform.pick(onError: (e, _) => reported = e);
      expect(result, isNull);
      expect(reported, isA<PlatformException>());
    });
  });

  group('copyToStorage', () {
    test('returns the copied path', () async {
      final path = await platform.copyToStorage('content://test', fileName: 'a');
      expect(path, '/data/ringtones/test.mp3');
      expect(calls.single.arguments, <String, Object?>{
        'uri': 'content://test',
        'fileName': 'a',
      });
    });

    test('reports a native copy failure through onError and returns null',
        () async {
      respond = (_) => throw PlatformException(
            code: 'copy_failed',
            message: 'Could not open content://test for reading',
          );
      Object? reported;
      final path = await platform.copyToStorage(
        'content://test',
        onError: (e, _) => reported = e,
      );
      expect(path, isNull);
      expect((reported! as PlatformException).code, 'copy_failed');
    });
  });

  group('playPreview', () {
    test('plays on the alarm stream by default', () async {
      await platform.playPreview('content://test');
      expect(calls.single.arguments, <String, Object?>{
        'uri': 'content://test',
        'volume': 1.0,
        'usage': 'alarm',
        'loop': false,
        'vibrate': false,
        'vibrationPattern': null,
      });
    });

    test('forwards asset and file uris unchanged', () async {
      for (final uri in [
        'asset:///assets/sounds/beep.wav',
        '/data/user/0/app/files/ringtones/a.ogg',
        'file:///data/user/0/app/files/ringtones/a.ogg',
      ]) {
        calls.clear();
        await platform.playPreview(uri);
        expect((calls.single.arguments as Map<Object?, Object?>)['uri'], uri);
      }
    });

    test('forwards vibration in milliseconds', () async {
      await platform.playPreviewWithOptions(
        'content://test',
        options: const RingtonePreviewOptions(
          vibrate: true,
          vibrationPattern: [
            Duration.zero,
            Duration(milliseconds: 250),
            Duration(seconds: 1),
          ],
        ),
      );
      final args = calls.single.arguments as Map<Object?, Object?>;
      expect(args['vibrate'], true);
      expect(args['vibrationPattern'], [0, 250, 1000]);
    });

    test('forwards loop', () async {
      await platform.playPreviewWithOptions(
        'content://test',
        options: const RingtonePreviewOptions(loop: true),
      );
      final args = calls.single.arguments as Map<Object?, Object?>;
      expect(args['loop'], true);
      expect(args['usage'], 'alarm');
    });

    test('forwards a custom usage and volume', () async {
      await platform.playPreview(
        'content://test',
        volume: 0.4,
        usage: RingtonePreviewUsage.ringtone,
      );
      final args = calls.single.arguments as Map<Object?, Object?>;
      expect(args['usage'], 'ringtone');
      expect(args['volume'], 0.4);
    });

    test('completes without throwing when the channel fails', () async {
      respond = (_) => throw PlatformException(code: 'boom');
      await expectLater(platform.playPreview('content://test'), completes);
    });
  });

  group('isPreviewPlaying', () {
    test('returns what the platform reports', () async {
      respond = (call) => call.method == 'isPreviewPlaying' ? true : null;
      expect(await platform.isPreviewPlaying(), isTrue);
      expect(calls.single.method, 'isPreviewPlaying');
    });

    test('returns false when the channel fails', () async {
      respond = (_) => throw PlatformException(code: 'boom');
      expect(await platform.isPreviewPlaying(), isFalse);
    });
  });

  group('pause, resume and seek', () {
    test('call the matching native methods', () async {
      await platform.pausePreview();
      await platform.resumePreview();
      await platform.seekPreview(const Duration(milliseconds: 2500));
      expect(calls.map((c) => c.method), [
        'pausePreview',
        'resumePreview',
        'seekPreview',
      ]);
      expect(calls.last.arguments, <String, Object?>{'position': 2500});
    });

    test('complete without throwing when the channel fails', () async {
      respond = (_) => throw PlatformException(code: 'boom');
      await expectLater(platform.pausePreview(), completes);
      await expectLater(platform.resumePreview(), completes);
      await expectLater(platform.seekPreview(Duration.zero), completes);
    });
  });

  group('previewPositions', () {
    const positions = EventChannel('flutter_ringtone/preview_position');

    tearDown(() {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockStreamHandler(positions, null);
    });

    test('parses positions and skips malformed ones', () async {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockStreamHandler(
        positions,
        MockStreamHandler.inline(onListen: (arguments, sink) {
          sink.success(<String, Object>{
            'uri': 'content://a',
            'position': 1200,
            'duration': 3000,
          });
          sink.success(<String, Object>{'uri': 'content://a'});
          sink.success(<String, Object>{
            'uri': 'content://a',
            'position': 0,
            'duration': -1,
          });
          sink.endOfStream();
        }),
      );
      final received =
          await MethodChannelFlutterRingtone().previewPositions.toList();
      expect(received, const [
        RingtonePreviewPosition(
          uri: 'content://a',
          position: Duration(milliseconds: 1200),
          duration: Duration(seconds: 3),
        ),
        RingtonePreviewPosition(uri: 'content://a', position: Duration.zero),
      ]);
    });

    test('is a broadcast stream', () {
      expect(
        MethodChannelFlutterRingtone().previewPositions.isBroadcast,
        isTrue,
      );
    });
  });

  group('previewEvents', () {
    const events = EventChannel('flutter_ringtone/preview_events');

    void sendEvents(List<Object?> sent) {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockStreamHandler(
        events,
        MockStreamHandler.inline(onListen: (arguments, sink) {
          for (final event in sent) {
            sink.success(event);
          }
          sink.endOfStream();
        }),
      );
    }

    tearDown(() {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockStreamHandler(events, null);
    });

    test('parses state events and skips unknown ones', () async {
      sendEvents(<Object?>[
        <String, Object>{'state': 'started', 'uri': 'content://a'},
        <String, Object>{'state': 'rewinding', 'uri': 'content://a'},
        <String, Object>{'state': 'paused', 'uri': 'content://a'},
        'not a map',
        <String, Object>{'state': 'stopped', 'uri': 'content://a'},
        <String, Object>{'state': 'completed', 'uri': 'content://b'},
      ]);
      final received =
          await MethodChannelFlutterRingtone().previewEvents.toList();
      expect(received, const [
        RingtonePreviewEvent(
          state: RingtonePreviewState.started,
          uri: 'content://a',
        ),
        RingtonePreviewEvent(
          state: RingtonePreviewState.paused,
          uri: 'content://a',
        ),
        RingtonePreviewEvent(
          state: RingtonePreviewState.stopped,
          uri: 'content://a',
        ),
        RingtonePreviewEvent(
          state: RingtonePreviewState.completed,
          uri: 'content://b',
        ),
      ]);
    });

    test('is a broadcast stream', () {
      expect(MethodChannelFlutterRingtone().previewEvents.isBroadcast, isTrue);
    });

    test('parsePreviewEvent rejects malformed events', () {
      final parse = MethodChannelFlutterRingtone.parsePreviewEvent;
      expect(parse(null), isNull);
      expect(parse(<String, Object>{'state': 'started'}), isNull);
      expect(parse(<String, Object>{'state': 1, 'uri': 'x'}), isNull);
    });
  });

  group('getDefault', () {
    test('returns the default sound for each type', () async {
      respond = (call) => <String, Object>{
            'uri': 'content://media/internal/audio/media/7',
            'title': 'Cesium',
            'isDefault': false,
          };
      for (final type in RingtoneType.values) {
        calls.clear();
        expect(
          await platform.getDefault(type),
          const RingtoneResult(
            uri: 'content://media/internal/audio/media/7',
            title: 'Cesium',
          ),
        );
        expect(calls.single.method, 'getDefault');
        expect(calls.single.arguments, <String, Object?>{'type': type.name});
      }
    });

    test('returns null for a silent default', () async {
      respond = (_) => null;
      expect(await platform.getDefault(RingtoneType.alarm), isNull);
    });

    test('returns null for a malformed reply or a failure', () async {
      respond = (_) => <String, Object>{'uri': 'content://x'};
      expect(await platform.getDefault(RingtoneType.alarm), isNull);
      respond = (_) => throw PlatformException(code: 'boom');
      expect(await platform.getDefault(RingtoneType.alarm), isNull);
    });
  });

  group('getRingtones', () {
    test('returns an empty list', () async {
      expect(await platform.getRingtones(), isEmpty);
    });

    test('parses items and skips malformed rows', () async {
      respond = (_) => <Object?>[
            <String, Object>{'id': 1, 'uri': 'content://a', 'title': 'A'},
            <String, Object>{'id': 'bad', 'uri': 'content://b', 'title': 'B'},
            'not a map',
          ];
      final items = await platform.getRingtones();
      expect(items, const [
        RingtoneItem(id: 1, uri: 'content://a', title: 'A'),
      ]);
    });

    test('keeps ids larger than 32 bits', () async {
      const id = 5000000000;
      respond = (_) => <Object?>[
            <String, Object>{'id': id, 'uri': 'content://a', 'title': 'A'},
          ];
      final items = await platform.getRingtones();
      expect(items.single.id, id);
    });
  });
}
