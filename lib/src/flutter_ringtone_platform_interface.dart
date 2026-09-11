import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'flutter_ringtone_method_channel.dart';
import 'types.dart';

/// The interface that platform-specific implementations of flutter_ringtone
/// must implement.
abstract class FlutterRingtonePlatform extends PlatformInterface {
  FlutterRingtonePlatform() : super(token: _token);

  static final Object _token = Object();

  static FlutterRingtonePlatform _instance = MethodChannelFlutterRingtone();

  static FlutterRingtonePlatform get instance => _instance;

  static set instance(FlutterRingtonePlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  /// Sets the platform instance. Used for testing.
  static void setPlatformInstance(FlutterRingtonePlatform instance) {
    _instance = instance;
  }

  Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  });

  Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  });

  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  });

  Future<void> stopPreview();

  Future<List<RingtoneItem>> getRingtones({
    bool alarms = true,
    bool ringtones = true,
    bool notifications = false,
  });
}
