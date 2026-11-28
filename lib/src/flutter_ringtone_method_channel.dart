import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'flutter_ringtone_platform_interface.dart';
import 'types.dart';

/// Method channel implementation of [FlutterRingtonePlatform].
class MethodChannelFlutterRingtone extends FlutterRingtonePlatform {
  static const MethodChannel _channel = MethodChannel('flutter_ringtone');
  static const EventChannel _previewEventChannel =
      EventChannel('flutter_ringtone/preview_events');

  Stream<RingtonePreviewEvent>? _previewEvents;

  @override
  Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async {
    try {
      final result = await _channel.invokeMethod<Map<Object?, Object?>>(
        'pickRingtone',
        <String, dynamic>{
          'includeAlarms': options.includeAlarms,
          'includeRingtones': options.includeRingtones,
          'includeNotifications': options.includeNotifications,
          'hideSilent': options.hideSilent,
          'hideDefault': options.hideDefault,
          'existingUri': options.existingUri,
          'title': options.title,
        },
      );
      if (result == null) return null;
      final uri = result['uri'] as String?;
      final title = result['title'] as String?;
      if (uri == null || title == null) return null;
      return RingtoneResult(
        uri: uri,
        title: title,
        isDefault: result['isDefault'] as bool? ?? false,
      );
    } catch (e, s) {
      onError?.call(e, s);
      return null;
    }
  }

  @override
  Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  }) async {
    try {
      final path = await _channel.invokeMethod<String>(
        'copyRingtoneToStorage',
        <String, dynamic>{
          'uri': uri,
          'fileName': fileName,
        },
      );
      return path;
    } catch (e, s) {
      // Native copy failures arrive as PlatformException(code: 'copy_failed').
      onError?.call(e, s);
      return null;
    }
  }

  @override
  Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
  }) {
    return playPreviewWithOptions(
      uri,
      options: RingtonePreviewOptions(volume: volume, usage: usage),
    );
  }

  @override
  Future<void> playPreviewWithOptions(
    String uri, {
    RingtonePreviewOptions options = const RingtonePreviewOptions(),
  }) async {
    try {
      await _channel.invokeMethod<void>(
        'playPreview',
        <String, dynamic>{
          'uri': uri,
          'volume': options.volume,
          'usage': options.usage.name,
          'loop': options.loop,
        },
      );
    } catch (_) {
      // No-op on unsupported platforms (the plugin is Android-only)
    }
  }

  @override
  Future<void> stopPreview() async {
    try {
      await _channel.invokeMethod<void>('stopPreview');
    } catch (_) {
      // No-op on unsupported platform
    }
  }

  @override
  Future<bool> isPreviewPlaying() async {
    try {
      return await _channel.invokeMethod<bool>('isPreviewPlaying') ?? false;
    } catch (_) {
      return false;
    }
  }

  @override
  Stream<RingtonePreviewEvent> get previewEvents {
    // The plugin only exists on Android. Elsewhere, listening to the event
    // channel would report a missing plugin error.
    if (kIsWeb || defaultTargetPlatform != TargetPlatform.android) {
      return const Stream<RingtonePreviewEvent>.empty();
    }
    return _previewEvents ??= _previewEventChannel
        .receiveBroadcastStream()
        .map(parsePreviewEvent)
        .where((event) => event != null)
        .cast<RingtonePreviewEvent>();
  }

  /// Parses one native event (`{state: String, uri: String}`). Returns `null`
  /// for malformed events and states this version does not know.
  @visibleForTesting
  static RingtonePreviewEvent? parsePreviewEvent(Object? raw) {
    if (raw is! Map<Object?, Object?>) return null;
    final name = raw['state'];
    final uri = raw['uri'];
    if (name is! String || uri is! String) return null;
    for (final state in RingtonePreviewState.values) {
      if (state.name == name) {
        return RingtonePreviewEvent(state: state, uri: uri);
      }
    }
    return null;
  }

  @override
  Future<List<RingtoneItem>> getRingtones({
    bool alarms = true,
    bool ringtones = true,
    bool notifications = false,
  }) async {
    try {
      final result = await _channel.invokeMethod<List<Object?>>(
        'getRingtones',
        <String, dynamic>{
          'alarms': alarms,
          'ringtones': ringtones,
          'notifications': notifications,
        },
      );
      if (result == null) return [];
      final items = <RingtoneItem>[];
      for (final raw in result) {
        if (raw is! Map<Object?, Object?>) continue;
        final id = raw['id'];
        final uri = raw['uri'];
        final title = raw['title'];
        if (id is int && uri is String && title is String) {
          items.add(RingtoneItem(id: id, uri: uri, title: title));
        }
      }
      return items;
    } catch (_) {
      return [];
    }
  }
}
