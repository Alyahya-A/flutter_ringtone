import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_ringtone/src/flutter_ringtone_method_channel.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  final MethodChannelFlutterRingtone platform = MethodChannelFlutterRingtone();
  const MethodChannel channel = MethodChannel('flutter_ringtone');

  setUp(() {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(channel, (MethodCall methodCall) async {
      switch (methodCall.method) {
        case 'pickRingtone':
          return <String, String>{'uri': 'content://test', 'title': 'Test'};
        case 'copyRingtoneToStorage':
          return '/data/ringtones/test.mp3';
        case 'playPreview':
        case 'stopPreview':
          return null;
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

  test('pickRingtone', () async {
    final result = await platform.pick();
    expect(result, isNotNull);
    expect(result!.uri, 'content://test');
    expect(result.title, 'Test');
  });

  test('copyToStorage', () async {
    final path = await platform.copyToStorage('content://test');
    expect(path, '/data/ringtones/test.mp3');
  });

  test('getRingtones returns empty list', () async {
    final items = await platform.getRingtones();
    expect(items, isEmpty);
  });
}
