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
      });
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
