import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_ringtone/flutter_ringtone.dart';
import 'package:flutter_ringtone/src/flutter_ringtone_method_channel.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

// Extends the platform interface without overriding the newer methods.
class MinimalRingtonePlatform extends FlutterRingtonePlatform {
  @override
  Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async =>
      null;

  @override
  Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async =>
      null;

  @override
  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  }) async {}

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
  Future<bool> isPreviewPlaying() async => true;

  @override
  Stream<RingtonePreviewEvent> get previewEvents => Stream.value(
        const RingtonePreviewEvent(
          state: RingtonePreviewState.started,
          uri: 'content://test',
        ),
      );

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
    FlutterRingtonePlatform.instance = mock;

    final result = await FlutterRingtone.pick();
    expect(result, isNotNull);
    expect(result!.uri, 'content://test');
    expect(result.title, 'Test');
    expect(result.isDefault, isTrue);
  });

  test('playPreview defaults to the alarm usage', () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.instance = mock;

    await FlutterRingtone.playPreview('content://test');
    expect(mock.lastUsage, RingtonePreviewUsage.alarm);
  });

  test('preview state delegates to platform', () async {
    FlutterRingtonePlatform.instance = MockFlutterRingtonePlatform();

    expect(await FlutterRingtone.isPreviewPlaying(), isTrue);
    expect(
      await FlutterRingtone.previewEvents.first,
      const RingtonePreviewEvent(
        state: RingtonePreviewState.started,
        uri: 'content://test',
      ),
    );
  });

  test('platforms that extend the interface get preview state defaults',
      () async {
    FlutterRingtonePlatform.instance = MinimalRingtonePlatform();

    expect(await FlutterRingtone.isPreviewPlaying(), isFalse);
    expect(await FlutterRingtone.previewEvents.isEmpty, isTrue);
  });
}
