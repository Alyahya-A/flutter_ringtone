import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'flutter_ringtone_method_channel.dart';
import 'types.dart';

/// The interface that platform implementations of flutter_ringtone extend.
///
/// Apps call the static methods on `FlutterRingtone` instead of this class.
/// Use it to provide another implementation, or a fake in tests:
///
/// ```dart
/// class FakeRingtonePlatform extends FlutterRingtonePlatform {
///   // override pick, copyToStorage, ...
/// }
///
/// FlutterRingtonePlatform.instance = FakeRingtonePlatform();
/// ```
///
/// Implementations must extend this class (not implement it), so that new
/// methods added later get a default and do not break them.
abstract class FlutterRingtonePlatform extends PlatformInterface {
  /// Creates a platform implementation. Subclasses call this constructor.
  FlutterRingtonePlatform() : super(token: _token);

  static final Object _token = Object();

  static FlutterRingtonePlatform _instance = MethodChannelFlutterRingtone();

  /// The implementation in use.
  ///
  /// Defaults to [MethodChannelFlutterRingtone], which talks to the Android
  /// plugin. Setting it replaces the implementation, for example with a fake
  /// in tests. The new value must extend [FlutterRingtonePlatform].
  static FlutterRingtonePlatform get instance => _instance;

  static set instance(FlutterRingtonePlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  /// Opens the system ringtone picker configured by [options].
  ///
  /// Completes with the chosen sound, or `null` when the user cancels or
  /// picks *Silent*. Errors are passed to [onError] and the future completes
  /// with `null`; it never throws.
  Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  });

  /// Copies the sound at [uri] into the app's private storage.
  ///
  /// [fileName] is the base name of the copy; the extension is added from
  /// the sound's type. Completes with the absolute path of the copy, or
  /// `null` on failure. Errors are passed to [onError]; it never throws.
  Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  });

  /// Plays a preview of the sound at [uri], stopping any preview already
  /// playing. [uri] is a content URI, `asset:///<key>` or a file path.
  ///
  /// [volume] goes from 0.0 to 1.0. [usage] picks the audio stream, which
  /// decides which device volume applies. Completes once the sound plays or
  /// cannot be played; never throws. Does nothing on unsupported platforms.
  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  });

  /// Plays a preview of the sound at [uri] with [options], stopping any
  /// preview already playing.
  ///
  /// `FlutterRingtone.playPreview` calls this only when a newer option is
  /// used (for example [RingtonePreviewOptions.loop]), and [playPreview]
  /// otherwise. The default implementation calls [playPreview] and ignores
  /// the newer options, so implementations written for 1.0 keep working.
  Future<void> playPreviewWithOptions(
    String uri, {
    RingtonePreviewOptions options = const RingtonePreviewOptions(),
  }) {
    return playPreview(uri, volume: options.volume, usage: options.usage);
  }

  /// Stops the preview started by [playPreview], if one is playing.
  Future<void> stopPreview();

  /// Pauses the playing preview. The default implementation does nothing.
  Future<void> pausePreview() async {}

  /// Resumes a paused preview. The default implementation does nothing.
  Future<void> resumePreview() async {}

  /// Moves the preview to [position] from the start. The default
  /// implementation does nothing.
  Future<void> seekPreview(Duration position) async {}

  /// Positions of the playing preview, for progress bars. Empty on
  /// unsupported platforms and in the default implementation.
  Stream<RingtonePreviewPosition> get previewPositions =>
      const Stream<RingtonePreviewPosition>.empty();

  /// Whether a preview is playing right now.
  ///
  /// Completes with `false` on unsupported platforms. The default
  /// implementation always returns `false`.
  Future<bool> isPreviewPlaying() async => false;

  /// A broadcast stream of preview state changes: started, paused, stopped
  /// and completed, each with the uri of the sound.
  ///
  /// Empty on unsupported platforms and in the default implementation.
  Stream<RingtonePreviewEvent> get previewEvents =>
      const Stream<RingtonePreviewEvent>.empty();

  /// The device's current default sound for [type], or `null` when it is
  /// set to silent, on unsupported platforms, on failure, and in the default
  /// implementation.
  Future<RingtoneResult?> getDefault(RingtoneType type) async => null;

  /// Lists the system sounds of the selected kinds: [alarms], [ringtones]
  /// and [notifications].
  ///
  /// Completes with an empty list on unsupported platforms or on failure.
  Future<List<RingtoneItem>> getRingtones({
    bool alarms = true,
    bool ringtones = true,
    bool notifications = false,
  });
}
