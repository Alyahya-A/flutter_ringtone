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

class RecordingMinimalPlatform extends MinimalRingtonePlatform {
  final played = <String>[];

  @override
  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  }) async {
    played.add('$uri $volume ${usage.name}');
  }
}

class MockFlutterRingtonePlatform
    with MockPlatformInterfaceMixin
    implements FlutterRingtonePlatform {
  RingtonePreviewUsage? lastUsage;
  RingtonePreviewOptions? lastOptions;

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
  Future<void> playPreviewWithOptions(
    String uri, {
    RingtonePreviewOptions options = const RingtonePreviewOptions(),
  }) async {
    lastOptions = options;
  }

  @override
  Future<void> stopPreview() async {}

  @override
  Future<bool> isPreviewPlaying() async => true;

  @override
  Future<RingtoneResult?> getDefault(RingtoneType type) async =>
      RingtoneResult(uri: 'content://default/${type.name}', title: 'Default');

  final controls = <String>[];

  @override
  Future<void> pausePreview() async => controls.add('pause');

  @override
  Future<void> resumePreview() async => controls.add('resume');

  @override
  Future<void> seekPreview(Duration position) async =>
      controls.add('seek ${position.inMilliseconds}');

  @override
  Stream<RingtonePreviewPosition> get previewPositions => Stream.value(
        const RingtonePreviewPosition(
          uri: 'content://test',
          position: Duration(seconds: 1),
          duration: Duration(seconds: 3),
        ),
      );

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

  test('playPreview with loop passes the options to the platform', () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.instance = mock;

    await FlutterRingtone.playPreview('content://test', volume: 0.3, loop: true);
    expect(
      mock.lastOptions,
      const RingtonePreviewOptions(volume: 0.3, loop: true),
    );
    expect(mock.lastUsage, isNull);
  });

  test('playPreview with vibrate passes the options to the platform',
      () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.instance = mock;

    await FlutterRingtone.playPreview(
      'content://test',
      vibrate: true,
      vibrationPattern: const [Duration.zero, Duration(milliseconds: 100)],
    );
    expect(
      mock.lastOptions,
      const RingtonePreviewOptions(
        vibrate: true,
        vibrationPattern: [Duration.zero, Duration(milliseconds: 100)],
      ),
    );
    expect(mock.lastUsage, isNull);
  });

  test('RingtonePreviewOptions compares patterns by value', () {
    expect(
      RingtonePreviewOptions(
        vibrate: true,
        vibrationPattern: [const Duration(seconds: 1)],
      ),
      RingtonePreviewOptions(
        vibrate: true,
        vibrationPattern: [const Duration(seconds: 1)],
      ),
    );
    expect(
      RingtonePreviewOptions(vibrationPattern: [const Duration(seconds: 1)])
          .hashCode,
      RingtonePreviewOptions(vibrationPattern: [const Duration(seconds: 1)])
          .hashCode,
    );
  });

  test('playPreview without newer options keeps calling playPreview',
      () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.instance = mock;

    await FlutterRingtone.playPreview(
      'content://test',
      usage: RingtonePreviewUsage.media,
    );
    expect(mock.lastUsage, RingtonePreviewUsage.media);
    expect(mock.lastOptions, isNull);
  });

  test('playPreviewWithOptions falls back to playPreview by default',
      () async {
    final platform = RecordingMinimalPlatform();
    await platform.playPreviewWithOptions(
      'content://test',
      options: const RingtonePreviewOptions(
        volume: 0.2,
        usage: RingtonePreviewUsage.ringtone,
        loop: true,
      ),
    );
    expect(platform.played, ['content://test 0.2 ringtone']);
  });

  test('getDefault delegates to platform', () async {
    FlutterRingtonePlatform.instance = MockFlutterRingtonePlatform();

    final sound = await FlutterRingtone.getDefault(RingtoneType.notification);
    expect(sound!.uri, 'content://default/notification');
  });

  test('getDefault is null for platforms that do not override it', () async {
    FlutterRingtonePlatform.instance = MinimalRingtonePlatform();

    expect(await FlutterRingtone.getDefault(RingtoneType.alarm), isNull);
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
    expect(await FlutterRingtone.previewPositions.isEmpty, isTrue);
    await FlutterRingtone.pausePreview();
    await FlutterRingtone.resumePreview();
    await FlutterRingtone.seekPreview(const Duration(seconds: 1));
  });

  test('pause, resume, seek and positions delegate to platform', () async {
    final mock = MockFlutterRingtonePlatform();
    FlutterRingtonePlatform.instance = mock;

    await FlutterRingtone.pausePreview();
    await FlutterRingtone.resumePreview();
    await FlutterRingtone.seekPreview(const Duration(milliseconds: 1500));
    expect(mock.controls, ['pause', 'resume', 'seek 1500']);
    final position = await FlutterRingtone.previewPositions.first;
    expect(position.position, const Duration(seconds: 1));
    expect(position.duration, const Duration(seconds: 3));
  });
}
