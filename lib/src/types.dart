/// Result returned when the user picks a ringtone from the native picker.
///
/// Pick-only; call [FlutterRingtone.copyToStorage] separately if you need a
/// local file path.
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
  /// The sound started playing.
  started,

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
