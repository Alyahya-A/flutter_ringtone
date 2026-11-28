import 'package:flutter/foundation.dart';

/// A sound with its uri and title: what the user picked with
/// [FlutterRingtone.pick], or the device default from
/// [FlutterRingtone.getDefault].
///
/// Call [FlutterRingtone.copyToStorage] separately if you need a local file
/// path.
class RingtoneResult {
  /// Creates a picker result. The plugin builds these; tests and fakes can
  /// too.
  const RingtoneResult({
    required this.uri,
    required this.title,
    this.isDefault = false,
  });

  /// Content URI (`content://...`).
  final String uri;

  /// Human-readable ringtone name.
  final String title;

  /// Whether the user picked the picker's *Default* entry, which follows the
  /// system default sound instead of pointing at one specific file.
  final bool isDefault;

  @override
  String toString() =>
      'RingtoneResult(uri: $uri, title: $title, isDefault: $isDefault)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtoneResult &&
          runtimeType == other.runtimeType &&
          uri == other.uri &&
          title == other.title &&
          isDefault == other.isDefault;

  @override
  int get hashCode => Object.hash(uri, title, isDefault);
}

/// A kind of system sound.
enum RingtoneType {
  /// Alarm sounds.
  alarm,

  /// Ringtones for incoming calls.
  ringtone,

  /// Notification sounds.
  notification,
}

/// Item returned by [FlutterRingtone.getRingtones] for building a custom picker UI.
class RingtoneItem {
  /// Creates a list item. The plugin builds these; tests and fakes can too.
  const RingtoneItem({
    required this.id,
    required this.uri,
    required this.title,
  });

  /// MediaStore cursor `_ID` column (row ID), a 64-bit value.
  final int id;

  /// Content URI.
  final String uri;

  /// Human-readable name.
  final String title;

  @override
  String toString() => 'RingtoneItem(id: $id, uri: $uri, title: $title)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtoneItem &&
          runtimeType == other.runtimeType &&
          id == other.id &&
          uri == other.uri &&
          title == other.title;

  @override
  int get hashCode => Object.hash(id, uri, title);
}

/// Options for the native ringtone picker intent.
class RingtonePickerOptions {
  /// Creates picker options. By default the picker shows alarms and
  /// ringtones, with the *Default* entry and without *Silent*.
  const RingtonePickerOptions({
    this.includeAlarms = true,
    this.includeRingtones = true,
    this.includeNotifications = false,
    this.hideSilent = true,
    this.hideDefault = false,
    this.existingUri,
    this.title,
  });

  /// Include alarm sounds.
  final bool includeAlarms;

  /// Include ringtone sounds.
  final bool includeRingtones;

  /// Include notification sounds.
  final bool includeNotifications;

  /// Hide "Silent" option.
  final bool hideSilent;

  /// Hide "Default" option.
  final bool hideDefault;

  /// Content URI of the current choice, highlighted when the picker opens.
  final String? existingUri;

  /// Title shown at the top of the picker.
  final String? title;

  @override
  String toString() =>
      'RingtonePickerOptions(includeAlarms: $includeAlarms, '
      'includeRingtones: $includeRingtones, includeNotifications: '
      '$includeNotifications, hideSilent: $hideSilent, hideDefault: $hideDefault, '
      'existingUri: $existingUri, title: $title)';
}

/// Where a preview is, from [FlutterRingtone.previewPositions].
class RingtonePreviewPosition {
  /// Creates a position. The plugin builds these; tests and fakes can too.
  const RingtonePreviewPosition({
    required this.uri,
    required this.position,
    this.duration,
  });

  /// The uri the preview was started with.
  final String uri;

  /// Time from the start of the sound.
  final Duration position;

  /// Length of the sound, or `null` when it is not known.
  final Duration? duration;

  @override
  String toString() => 'RingtonePreviewPosition(uri: $uri, '
      'position: $position, duration: $duration)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtonePreviewPosition &&
          runtimeType == other.runtimeType &&
          uri == other.uri &&
          position == other.position &&
          duration == other.duration;

  @override
  int get hashCode => Object.hash(uri, position, duration);
}

/// How a preview plays, for [FlutterRingtonePlatform.playPreviewWithOptions].
///
/// Apps pass these as named arguments of [FlutterRingtone.playPreview].
class RingtonePreviewOptions {
  /// Creates preview options. The defaults match [FlutterRingtone.playPreview].
  const RingtonePreviewOptions({
    this.volume = 1.0,
    this.usage = RingtonePreviewUsage.alarm,
    this.loop = false,
    this.vibrate = false,
    this.vibrationPattern,
  });

  /// From 0.0 to 1.0, relative to the device volume of [usage].
  final double volume;

  /// The audio stream, which decides which volume slider applies.
  final RingtonePreviewUsage usage;

  /// Play again from the start until the preview is stopped.
  final bool loop;

  /// Vibrate while the preview plays. Needs the `VIBRATE` permission in the
  /// app's manifest; without it, this is ignored.
  final bool vibrate;

  /// The vibration when [vibrate] is set: wait, vibrate, wait, vibrate, ...
  /// repeated while the preview plays. `null` uses
  /// [defaultVibrationPattern].
  final List<Duration>? vibrationPattern;

  /// Wait 0 ms, vibrate 800 ms, wait 800 ms, then again.
  static const List<Duration> defaultVibrationPattern = [
    Duration.zero,
    Duration(milliseconds: 800),
    Duration(milliseconds: 800),
  ];

  /// Whether only the options of the first version are used ([volume] and
  /// [usage]), so [FlutterRingtonePlatform.playPreview] can play it.
  bool get usesOnlyBasicOptions => !loop && !vibrate;

  @override
  String toString() => 'RingtonePreviewOptions(volume: $volume, '
      'usage: ${usage.name}, loop: $loop, vibrate: $vibrate, '
      'vibrationPattern: $vibrationPattern)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtonePreviewOptions &&
          runtimeType == other.runtimeType &&
          volume == other.volume &&
          usage == other.usage &&
          loop == other.loop &&
          vibrate == other.vibrate &&
          listEquals(vibrationPattern, other.vibrationPattern);

  @override
  int get hashCode => Object.hash(
        volume,
        usage,
        loop,
        vibrate,
        vibrationPattern == null ? null : Object.hashAll(vibrationPattern!),
      );
}

/// Audio usage a preview plays with, so it follows the matching volume slider.
enum RingtonePreviewUsage {
  /// Alarm volume (default).
  alarm,

  /// Ringtone volume.
  ringtone,

  /// Notification volume.
  notification,

  /// Media volume.
  media,
}

/// What happened to a preview, reported by [FlutterRingtone.previewEvents].
enum RingtonePreviewState {
  /// The sound started playing, or plays again after
  /// [FlutterRingtone.resumePreview].
  started,

  /// The preview was paused by [FlutterRingtone.pausePreview].
  paused,

  /// The preview was stopped before the end: by [FlutterRingtone.stopPreview],
  /// by a new [FlutterRingtone.playPreview], or by a playback error.
  stopped,

  /// The sound played to the end.
  completed,
}

/// A preview state change, from [FlutterRingtone.previewEvents].
class RingtonePreviewEvent {
  /// Creates an event. The plugin builds these; tests and fakes can too.
  const RingtonePreviewEvent({required this.state, required this.uri});

  /// The new state.
  final RingtonePreviewState state;

  /// The uri the preview was started with.
  final String uri;

  @override
  String toString() => 'RingtonePreviewEvent(state: ${state.name}, uri: $uri)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtonePreviewEvent &&
          runtimeType == other.runtimeType &&
          state == other.state &&
          uri == other.uri;

  @override
  int get hashCode => Object.hash(state, uri);
}
