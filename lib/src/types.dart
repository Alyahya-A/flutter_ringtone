/// Result returned when the user picks a ringtone from the native picker.
///
/// Pick-only; call [FlutterRingtone.copyToStorage] separately if you need a
/// local file path.
class RingtoneResult {
  const RingtoneResult({
    required this.uri,
    required this.title,
  });

  /// Content URI (`content://...`).
  final String uri;

  /// Human-readable ringtone name.
  final String title;

  @override
  String toString() => 'RingtoneResult(uri: $uri, title: $title)';

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is RingtoneResult &&
          runtimeType == other.runtimeType &&
          uri == other.uri &&
          title == other.title;

  @override
  int get hashCode => Object.hash(uri, title);
}

/// Item returned by [FlutterRingtone.getRingtones] for building a custom picker UI.
class RingtoneItem {
  const RingtoneItem({
    required this.id,
    required this.uri,
    required this.title,
  });

  /// MediaStore cursor `_ID` column (row ID).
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
  const RingtonePickerOptions({
    this.includeAlarms = true,
    this.includeRingtones = true,
    this.includeNotifications = false,
    this.hideSilent = true,
    this.hideDefault = false,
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

  @override
  String toString() =>
      'RingtonePickerOptions(includeAlarms: $includeAlarms, '
      'includeRingtones: $includeRingtones, includeNotifications: '
      '$includeNotifications, hideSilent: $hideSilent, hideDefault: $hideDefault)';
}
