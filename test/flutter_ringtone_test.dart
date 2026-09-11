import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_ringtone/flutter_ringtone.dart';
import 'package:flutter_ringtone/src/flutter_ringtone_method_channel.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class MockFlutterRingtonePlatform
    with MockPlatformInterfaceMixin
    implements FlutterRingtonePlatform {
  RingtonePreviewUsage? lastUsage;

  @override
  Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async =>
      const RingtoneResult(uri: 'content://test', title: 'Test', isDefault: true);

  @override
  Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async =>
      '/path/to/ringtone.mp3';

  @override
  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  }) async {
    lastUsage = usage;
  }

  @override
  Future<void> stopPreview() async {}

  @override
  Future<List<RingtoneItem>> getRingtones({
    bool alarms = true,
    bool ringtones = true,
    bool notifications = false,
  }) async =>
      [];
}

void main() {
  final FlutterRingtonePlatform initialPlatform = FlutterRingtonePlatform.instance;

  test('MethodChannelFlutterRingtone is the default instance', () {
    expect(initialPlatform, isInstanceOf<MethodChannelFlutterRingtone>());
  });

  test('pick delegates to platform', () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.setPlatformInstance(mock);

    final result = await FlutterRingtone.pick();
    expect(result, isNotNull);
    expect(result!.uri, 'content://test');
    expect(result.title, 'Test');
    expect(result.isDefault, isTrue);
  });

  test('playPreview defaults to the alarm usage', () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.setPlatformInstance(mock);

    await FlutterRingtone.playPreview('content://test');
    expect(mock.lastUsage, RingtonePreviewUsage.alarm);
  });
}
