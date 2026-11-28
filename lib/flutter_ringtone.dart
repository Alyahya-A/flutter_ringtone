/// Android-only Flutter plugin: native ringtone picker, copy to storage,
/// preview, and list. No setup, no permissions required.
///
/// Example:
/// ```dart
/// // Pick ringtone
/// final result = await FlutterRingtone.pick(
///   options: const RingtonePickerOptions(includeAlarms: true, includeRingtones: true),
/// );
/// if (result != null) {
///   print('${result.title} -> ${result.uri}');
///   final path = await FlutterRingtone.copyToStorage(result.uri, fileName: 'my_ringtone');
/// }
/// ```
library;

export 'src/flutter_ringtone_platform_interface.dart';
export 'src/types.dart';

import 'src/flutter_ringtone_platform_interface.dart';
import 'src/types.dart';

/// Static API for ringtone picker, copy, preview, and list.
class FlutterRingtone {
  FlutterRingtone._();

  /// Opens the Android native ringtone picker.
  ///
  /// Returns [RingtoneResult] with uri and title on success.
  /// Call [copyToStorage] separately if you need a local file path.
  /// Returns `null` if cancelled, on error, or when not on Android.
  ///
  /// **MethodChannel:** `pickRingtone` | Args:
  /// `includeAlarms`, `includeRingtones`, `includeNotifications`, `hideSilent`, `hideDefault`
  /// (all bool) | Returns: `{uri: String, title: String}` or `null`
  ///
  /// **Details:** Builds Intent(ACTION_RINGTONE_PICKER) from options. On success
  /// returns uri and title. On cancel/error returns null; calls [onError] if provided.
  ///
  /// **Sample:**
  /// ```dart
  /// final result = await FlutterRingtone.pick(
  ///   options: const RingtonePickerOptions(includeAlarms: true, includeRingtones: true),
  ///   onError: (e, s) => debugPrint('Pick failed: $e'),
  /// );
  /// if (result != null) print('${result.title} -> ${result.uri}');
  /// ```
  static Future<RingtoneResult?> pick({
    RingtonePickerOptions options = const RingtonePickerOptions(),
    void Function(Object error, StackTrace stackTrace)? onError,
  }) {
    return FlutterRingtonePlatform.instance.pick(
      options: options,
      onError: onError,
    );
  }

  /// Copies a ringtone from its content URI to the app's files directory.
  ///
  /// Writes to `filesDir/ringtones/`. Returns the absolute file path, or
  /// `null` on failure.
  ///
  /// **MethodChannel:** `copyRingtoneToStorage` | Args: `{uri: String, fileName: String?}`
  /// (fileName null → auto-generate; a trailing audio extension is dropped and
  /// names with `/` or `\` are rejected) | Returns: `String` (path) or `null`
  ///
  /// **Details:** Takes the extension from the MIME type with Android's `MimeTypeMap`
  /// (the source file's own extension first, for example ogg or mp3; mp3
  /// when unknown). Writes to
  /// `filesDir/ringtones/<fileName>.<ext>`. On error: returns null, calls [onError] if provided.
  ///
  /// **Sample:**
  /// ```dart
  /// final path = await FlutterRingtone.copyToStorage(
  ///   'content://media/...',
  ///   fileName: 'alarm',
  ///   onError: (e, s) => debugPrint('$e'),
  /// );
  /// // path == '/data/.../files/ringtones/alarm.mp3'
  /// ```
  static Future<String?> copyToStorage(
    String uri, {
    String? fileName,
    void Function(Object error, StackTrace stackTrace)? onError,
  }) {
    return FlutterRingtonePlatform.instance.copyToStorage(
      uri,
      fileName: fileName,
      onError: onError,
    );
  }

  /// Plays a preview of the ringtone at the given URI.
  ///
  /// [uri] can be:
  /// - a content URI, from [pick] or [getRingtones];
  /// - `asset:///<key>`, an asset of the app, with the key as in
  ///   `pubspec.yaml` (for example `asset:///assets/sounds/beep.mp3`, or
  ///   `asset:///packages/<package>/<key>` for an asset of a package);
  /// - a file path or `file://` URI, for example the result of
  ///   [copyToStorage].
  ///
  /// Android only; a no-op on other platforms.
  ///
  /// **MethodChannel:** `playPreview` | Args: `{uri: String, volume: double,`
  /// `usage: String, loop: bool, vibrate: bool, vibrationPattern: List<int>?}`
  /// (pattern in milliseconds) | Returns: nothing
  ///
  /// **Details:** Stops the previous preview before starting the new one, and
  /// plays with Android's `MediaPlayer` on the audio [usage] (default
  /// [RingtonePreviewUsage.alarm], so the preview follows the alarm volume
  /// slider). [volume] goes from 0.0 to 1.0 and works on every Android
  /// version. A sound the app cannot open itself (for example a custom
  /// ringtone in shared storage) is played by the system `Ringtone` instead,
  /// where [volume] needs Android 9 (API 28) or newer.
  ///
  /// With [loop] set, the sound plays again from the start until
  /// [stopPreview] (or a new preview) ends it, and never reports
  /// [RingtonePreviewState.completed]. Handy for alarm-style previews.
  ///
  /// With [vibrate] set, the phone vibrates while the sound plays, with
  /// [vibrationPattern] (wait, vibrate, wait, vibrate, ... repeated; default
  /// [RingtonePreviewOptions.defaultVibrationPattern]). Vibration stops when
  /// the preview pauses, stops or completes. **The app must declare the
  /// `VIBRATE` permission** in its own `AndroidManifest.xml`; the plugin does
  /// not. Without it, [vibrate] is silently ignored and the sound still plays.
  ///
  /// The future completes once the sound starts playing, or when it cannot
  /// be played. It never throws.
  ///
  /// **Sample:**
  /// ```dart
  /// await FlutterRingtone.playPreview(uri, volume: 0.5);
  /// await FlutterRingtone.playPreview(alarmUri, loop: true, vibrate: true);
  /// ```
  static Future<void> playPreview(
    String uri, {
    double volume = 1.0,
    RingtonePreviewUsage usage = RingtonePreviewUsage.alarm,
    bool loop = false,
    bool vibrate = false,
    List<Duration>? vibrationPattern,
  }) {
    final options = RingtonePreviewOptions(
      volume: volume,
      usage: usage,
      loop: loop,
      vibrate: vibrate,
      vibrationPattern: vibrationPattern,
    );
    final platform = FlutterRingtonePlatform.instance;
    // Platforms and test fakes written for 1.0 only override playPreview.
    if (options.usesOnlyBasicOptions) {
      return platform.playPreview(uri, volume: volume, usage: usage);
    }
    return platform.playPreviewWithOptions(uri, options: options);
  }

  /// Stops the currently playing preview.
  ///
  /// **MethodChannel:** `stopPreview` | Args: none | Returns: nothing
  ///
  /// **Details:** Stops the current preview. Call when disposing or navigating away;
  /// plugin also stops on activity detach.
  ///
  /// **Sample:**
  /// ```dart
  /// await FlutterRingtone.stopPreview();
  /// ```
  static Future<void> stopPreview() {
    return FlutterRingtonePlatform.instance.stopPreview();
  }

  /// Pauses the playing preview, keeping its position.
  ///
  /// Sends [RingtonePreviewState.paused]. Does nothing when no preview is
  /// playing, for sounds played by the system `Ringtone` fallback (sounds the
  /// app cannot open itself), and on other platforms.
  ///
  /// **MethodChannel:** `pausePreview` | Args: none | Returns: nothing
  ///
  /// **Sample:**
  /// ```dart
  /// await FlutterRingtone.pausePreview();
  /// ```
  static Future<void> pausePreview() {
    return FlutterRingtonePlatform.instance.pausePreview();
  }

  /// Resumes a preview paused by [pausePreview], where it was paused.
  ///
  /// Sends [RingtonePreviewState.started]. Does nothing when no preview is
  /// paused, and on other platforms.
  ///
  /// **MethodChannel:** `resumePreview` | Args: none | Returns: nothing
  ///
  /// **Sample:**
  /// ```dart
  /// await FlutterRingtone.resumePreview();
  /// ```
  static Future<void> resumePreview() {
    return FlutterRingtonePlatform.instance.resumePreview();
  }

  /// Moves the current preview to [position] from the start, while it plays
  /// or is paused.
  ///
  /// Negative positions count as zero. Called right after [playPreview],
  /// before the sound starts, the seek applies when it starts. Does nothing
  /// for sounds played by the system `Ringtone` fallback, and on other
  /// platforms.
  ///
  /// **MethodChannel:** `seekPreview` | Args: `{position: int}` (milliseconds)
  /// | Returns: nothing
  ///
  /// **Sample:**
  /// ```dart
  /// await FlutterRingtone.seekPreview(const Duration(seconds: 2));
  /// ```
  static Future<void> seekPreview(Duration position) {
    return FlutterRingtonePlatform.instance.seekPreview(position);
  }

  /// A broadcast stream of the preview's position, for progress bars.
  ///
  /// While someone listens, sends a [RingtonePreviewPosition] about 5 times a
  /// second while a preview plays, once when it starts, pauses or resumes, and
  /// once after each [seekPreview]. Nothing is sent for sounds played by the
  /// system `Ringtone` fallback. Empty on other platforms.
  ///
  /// **EventChannel:** `flutter_ringtone/preview_position` | Events:
  /// `{uri: String, position: int, duration: int}` (milliseconds, duration -1
  /// when unknown)
  ///
  /// **Sample:**
  /// ```dart
  /// FlutterRingtone.previewPositions.listen((p) {
  ///   final total = p.duration?.inMilliseconds ?? 0;
  ///   setState(() => progress =
  ///       total == 0 ? 0 : p.position.inMilliseconds / total);
  /// });
  /// ```
  static Stream<RingtonePreviewPosition> get previewPositions {
    return FlutterRingtonePlatform.instance.previewPositions;
  }

  /// Whether a preview is playing right now.
  ///
  /// `true` from the moment a preview starts until it pauses, stops or
  /// completes. Returns `false` on other platforms.
  ///
  /// **MethodChannel:** `isPreviewPlaying` | Args: none | Returns: `bool`
  ///
  /// **Sample:**
  /// ```dart
  /// if (await FlutterRingtone.isPreviewPlaying()) {
  ///   await FlutterRingtone.stopPreview();
  /// }
  /// ```
  static Future<bool> isPreviewPlaying() {
    return FlutterRingtonePlatform.instance.isPreviewPlaying();
  }

  /// A broadcast stream of preview state changes, for updating the UI.
  ///
  /// Each [RingtonePreviewEvent] has the new [RingtonePreviewState] and the
  /// uri the preview was started with:
  /// - [RingtonePreviewState.started] when the sound starts playing, and
  ///   again after [resumePreview].
  /// - [RingtonePreviewState.paused] after [pausePreview].
  /// - [RingtonePreviewState.stopped] when [stopPreview], a new
  ///   [playPreview] or a playback error ends it early. Starting a new
  ///   preview reports `stopped` for the old one first.
  /// - [RingtonePreviewState.completed] when it plays to the end.
  ///
  /// A preview that cannot be played at all sends no event. Empty on other
  /// platforms.
  ///
  /// **EventChannel:** `flutter_ringtone/preview_events` | Events:
  /// `{state: String, uri: String}`
  ///
  /// **Sample:**
  /// ```dart
  /// final sub = FlutterRingtone.previewEvents.listen((event) {
  ///   setState(() => playingUri =
  ///       event.state == RingtonePreviewState.started ? event.uri : null);
  /// });
  /// // later: sub.cancel();
  /// ```
  static Stream<RingtonePreviewEvent> get previewEvents {
    return FlutterRingtonePlatform.instance.previewEvents;
  }

  /// Returns the device's current default sound for [type]: the sound set in
  /// the phone's sound settings, with its uri and title.
  ///
  /// The uri points at the sound itself (for example
  /// `content://media/internal/audio/media/42`), not at the picker's
  /// *Default* entry, so [RingtoneResult.isDefault] is `false`. Pass it to
  /// [pick] as `existingUri`, to [playPreview] or to [copyToStorage].
  ///
  /// Returns `null` when that default is set to silent, on failure, and on
  /// other platforms. No permission needed.
  ///
  /// **MethodChannel:** `getDefault` | Args: `{type: String}` (`alarm`,
  /// `ringtone` or `notification`) | Returns: `{uri: String, title: String}`
  /// or `null`
  ///
  /// **Sample:**
  /// ```dart
  /// final alarm = await FlutterRingtone.getDefault(RingtoneType.alarm);
  /// if (alarm != null) print('Default alarm: ${alarm.title}');
  /// ```
  static Future<RingtoneResult?> getDefault(RingtoneType type) {
    return FlutterRingtonePlatform.instance.getDefault(type);
  }

  /// Returns a list of system ringtones for building a custom picker UI.
  ///
  /// Deduplicated by URI, sorted by title. Returns an empty list on error or
  /// on platforms other than Android.
  ///
  /// **MethodChannel:** `getRingtones` | Args: `{alarms: bool, ringtones: bool, notifications: bool}` |
  /// Returns: `List<{id: int, uri: String, title: String}>`
  ///
  /// **Details:** Cursor over RingtoneManager with type filter. Dedupe by URI, sort by title.
  /// `id` is MediaStore cursor `_ID` column.
  ///
  /// **Sample:**
  /// ```dart
  /// final items = await FlutterRingtone.getRingtones(alarms: true, ringtones: true);
  /// for (final item in items) {
  ///   // build ListTile, show preview on tap
  /// }
  /// ```
  static Future<List<RingtoneItem>> getRingtones({
    bool alarms = true,
    bool ringtones = true,
    bool notifications = false,
  }) {
    return FlutterRingtonePlatform.instance.getRingtones(
      alarms: alarms,
      ringtones: ringtones,
      notifications: notifications,
    );
  }
}
