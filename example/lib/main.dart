import 'dart:async';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_ringtone/flutter_ringtone.dart';

void main() {
  runApp(const ExampleApp());
}

class ExampleApp extends StatelessWidget {
  const ExampleApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'flutter_ringtone example',
      theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: Colors.teal), useMaterial3: true),
      home: const DemoPage(),
    );
  }
}

class DemoPage extends StatefulWidget {
  const DemoPage({super.key});

  @override
  State<DemoPage> createState() => _DemoPageState();
}

class _DemoPageState extends State<DemoPage> {
  RingtoneResult? _picked;
  String? _savedPath;
  String? _copiedFile;
  List<RingtoneItem> _items = [];
  bool _loadingList = false;
  final Map<RingtoneType, RingtoneResult?> _defaults = {};
  bool _defaultsLoaded = false;
  bool _listNotifications = false;
  double _volume = 0.6;
  RingtonePreviewUsage _usage = RingtonePreviewUsage.alarm;
  bool _loop = false;
  bool _vibrate = false;

  Future<void> _preview(String uri) =>
      FlutterRingtone.playPreview(uri, volume: _volume, usage: _usage, loop: _loop, vibrate: _vibrate);

  StreamSubscription<RingtonePreviewEvent>? _previewSub;
  StreamSubscription<RingtonePreviewPosition>? _positionSub;
  RingtonePreviewPosition? _position;
  RingtonePreviewEvent? _lastEvent;
  bool? _isPlaying;

  // The uri that is playing now, from previewEvents.
  String? get _playingUri =>
      _lastEvent?.state == RingtonePreviewState.started ? _lastEvent!.uri : null;

  @override
  void initState() {
    super.initState();
    _previewSub = FlutterRingtone.previewEvents.listen((event) {
      if (!mounted) return;
      setState(() {
        _lastEvent = event;
        final ended = event.state == RingtonePreviewState.stopped || event.state == RingtonePreviewState.completed;
        if (ended) _position = null;
      });
    });
    _positionSub = FlutterRingtone.previewPositions.listen((p) {
      if (mounted) setState(() => _position = p);
    });
  }

  @override
  void dispose() {
    _previewSub?.cancel();
    _positionSub?.cancel();
    FlutterRingtone.stopPreview();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context).textTheme;

    return Scaffold(
      appBar: AppBar(title: const Text('flutter_ringtone'), centerTitle: true),
      body: ListView(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
        children: [
          Text(
            'Each block below matches one part of the API. '
            'Full behavior needs Android.',
            style: t.bodyMedium?.copyWith(color: t.bodySmall?.color),
          ),
          const SizedBox(height: 20),

          _ApiBlock(
            title: 'FlutterRingtone.pick',
            hint:
                'Opens the system picker (current choice highlighted via existingUri). '
                'You get uri, title and isDefault, no file path.',
            footer: _picked == null
                ? null
                : '→ ${_picked!.title}${_picked!.isDefault ? ' (Default)' : ''}\n${_picked!.uri}',
            child: FilledButton.tonal(
              onPressed: () async {
                final r = await FlutterRingtone.pick(
                  options: RingtonePickerOptions(
                    includeAlarms: true,
                    includeRingtones: true,
                    existingUri: _picked?.uri,
                    title: 'Choose a sound',
                  ),
                  onError: (e, _) => debugPrint('pick failed: $e'),
                );
                if (!mounted) return;
                setState(() {
                  _picked = r;
                  _savedPath = null;
                  _copiedFile = null;
                });
              },
              child: const Text('Run pick()'),
            ),
          ),

          _ApiBlock(
            title: 'FlutterRingtone.copyToStorage',
            hint:
                'Copies a content URI into app storage (filesDir/ringtones/). '
                'Run after pick(), or pass any uri you already have.',
            footer: _savedPath == null ? null : '→ $_savedPath',
            child: Row(
              children: [
                Expanded(
                  child: FilledButton.tonal(
                    onPressed: _picked == null
                        ? null
                        : () async {
                            String? error;
                            final path = await FlutterRingtone.copyToStorage(
                              _picked!.uri,
                              fileName: 'example_ringtone',
                              onError: (e, _) => error = '$e',
                            );
                            if (!mounted) return;
                            setState(() {
                              _savedPath = path ?? 'failed: $error';
                              _copiedFile = path;
                            });
                          },
                    child: const Text('Run copyToStorage()'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: OutlinedButton(
                    onPressed: _copiedFile == null ? null : () => _preview(_copiedFile!),
                    child: const Text('Play the copy'),
                  ),
                ),
              ],
            ),
          ),

          _ApiBlock(
            title: 'playPreview with an asset',
            hint:
                'playPreview also takes asset:///<key> (an asset from pubspec.yaml) '
                'and file paths, like the copy above. Uses the settings of the '
                'next block.',
            child: Row(
              children: [
                Expanded(
                  child: FilledButton.tonal(
                    onPressed: () => _preview('asset:///assets/sounds/beep.wav'),
                    child: const Text('Play beep.wav'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: OutlinedButton(
                    onPressed: () => _preview('asset:///assets/sounds/missing.wav'),
                    child: const Text('Missing asset'),
                  ),
                ),
              ],
            ),
          ),

          _ApiBlock(
            title: 'playPreview / stopPreview',
            hint:
                'Plays the sound at a URI with the volume, stream, loop and vibrate below '
                '(rows in the getRingtones list use them too). Stop when '
                'leaving the screen (dispose calls stopPreview here).',
            footer: [
              'previewEvents → ${_lastEvent == null ? '(none yet)' : '${_lastEvent!.state.name} ${_lastEvent!.uri}'}',
              if (_isPlaying != null) 'isPreviewPlaying() → $_isPlaying',
            ].join('\n'),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Text('volume ${_volume.toStringAsFixed(1)}', style: t.bodySmall),
                    Expanded(
                      child: Slider(
                        value: _volume,
                        divisions: 10,
                        onChanged: (v) => setState(() => _volume = v),
                      ),
                    ),
                  ],
                ),
                Wrap(
                  spacing: 6,
                  children: [
                    for (final u in RingtonePreviewUsage.values)
                      ChoiceChip(
                        label: Text(u.name),
                        selected: _usage == u,
                        onSelected: (_) => setState(() => _usage = u),
                      ),
                  ],
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  dense: true,
                  title: const Text('loop'),
                  subtitle: const Text('Play again until stopPreview'),
                  value: _loop,
                  onChanged: (v) => setState(() => _loop = v),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  dense: true,
                  title: const Text('vibrate'),
                  subtitle: const Text('Default pattern; this app declares VIBRATE'),
                  value: _vibrate,
                  onChanged: (v) => setState(() => _vibrate = v),
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.tonal(
                        onPressed: _picked == null ? null : () => _preview(_picked!.uri),
                        child: const Text('playPreview'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: OutlinedButton(onPressed: () => FlutterRingtone.stopPreview(), child: const Text('stopPreview')),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: OutlinedButton(onPressed: () => FlutterRingtone.pausePreview(), child: const Text('pausePreview')),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: OutlinedButton(onPressed: () => FlutterRingtone.resumePreview(), child: const Text('resumePreview')),
                    ),
                  ],
                ),
                _PositionBar(position: _position),
                OutlinedButton(
                  onPressed: () async {
                    final playing = await FlutterRingtone.isPreviewPlaying();
                    if (mounted) setState(() => _isPlaying = playing);
                  },
                  child: const Text('isPreviewPlaying()'),
                ),
              ],
            ),
          ),

          _ApiBlock(
            title: 'FlutterRingtone.getDefault',
            hint:
                'Reads the current default sound for each type from the phone\'s '
                'sound settings. Tap a row to preview it.',
            extra: !_defaultsLoaded
                ? null
                : Column(
                    children: [
                      for (final type in RingtoneType.values)
                        ListTile(
                          dense: true,
                          contentPadding: EdgeInsets.zero,
                          leading: Text(type.name, style: t.labelMedium),
                          title: Text(_defaults[type]?.title ?? '(silent or not set)', maxLines: 1, overflow: TextOverflow.ellipsis),
                          subtitle: _defaults[type] == null ? null : Text(_defaults[type]!.uri, maxLines: 1, overflow: TextOverflow.ellipsis),
                          onTap: _defaults[type] == null ? null : () => _preview(_defaults[type]!.uri),
                        ),
                    ],
                  ),
            child: FilledButton.tonal(
              onPressed: () async {
                final found = <RingtoneType, RingtoneResult?>{
                  for (final type in RingtoneType.values) type: await FlutterRingtone.getDefault(type),
                };
                if (!mounted) return;
                setState(() {
                  _defaults
                    ..clear()
                    ..addAll(found);
                  _defaultsLoaded = true;
                });
              },
              child: const Text('Run getDefault()'),
            ),
          ),

          _ApiBlock(
            title: 'FlutterRingtone.getRingtones',
            hint:
                'Loads system ringtones so you can build your own list '
                '(e.g. ListView). Tap a row to preview.',
            footer: _items.isEmpty ? null : '${_items.length} items, first rows:',
            extra: _items.isEmpty
                ? null
                : ListView.separated(
                    shrinkWrap: true,
                    physics: const NeverScrollableScrollPhysics(),
                    itemCount: _items.length > 12 ? 12 : _items.length,
                    separatorBuilder: (context, index) => const Divider(height: 1),
                    itemBuilder: (context, i) {
                      final item = _items[i];
                      return ListTile(
                        dense: true,
                        leading: Icon(item.uri == _playingUri ? Icons.volume_up : Icons.music_note_outlined, size: 20),
                        title: Text(item.title, maxLines: 1, overflow: TextOverflow.ellipsis),
                        onTap: () => _preview(item.uri),
                      );
                    },
                  ),
            child: Row(
              children: [
                FilterChip(
                  label: const Text('notifications'),
                  selected: _listNotifications,
                  onSelected: (v) => setState(() => _listNotifications = v),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: FilledButton.tonal(
                    onPressed: _loadingList
                        ? null
                        : () async {
                            setState(() => _loadingList = true);
                            final list = await FlutterRingtone.getRingtones(
                              alarms: true,
                              ringtones: true,
                              notifications: _listNotifications,
                            );
                            if (!mounted) return;
                            setState(() {
                              _items = list;
                              _loadingList = false;
                            });
                          },
                    child: _loadingList ? const SizedBox(height: 20, width: 20, child: CircularProgressIndicator(strokeWidth: 2)) : const Text('Run getRingtones()'),
                  ),
                ),
              ],
            ),
          ),
          if (_items.length > 12)
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: Text('… and ${_items.length - 12} more (list truncated in demo)', style: t.bodySmall),
            ),
          const SizedBox(height: 24),
        ],
      ),
    );
  }
}

// previewPositions as a slider; dragging it calls seekPreview.
class _PositionBar extends StatelessWidget {
  const _PositionBar({required this.position});

  final RingtonePreviewPosition? position;

  static String _format(Duration d) => '${d.inMinutes}:${(d.inSeconds % 60).toString().padLeft(2, '0')}.${(d.inMilliseconds % 1000 ~/ 100)}';

  @override
  Widget build(BuildContext context) {
    final p = position;
    final total = p?.duration?.inMilliseconds ?? 0;
    final at = p?.position.inMilliseconds ?? 0;
    final t = Theme.of(context).textTheme;
    return Row(
      children: [
        Text(p == null ? '-:--' : _format(p.position), style: t.bodySmall),
        Expanded(
          child: Slider(
            value: total == 0 ? 0 : at.clamp(0, total).toDouble(),
            max: total == 0 ? 1 : total.toDouble(),
            onChanged: total == 0 ? null : (v) => FlutterRingtone.seekPreview(Duration(milliseconds: v.round())),
          ),
        ),
        Text(p?.duration == null ? '-:--' : _format(p!.duration!), style: t.bodySmall),
      ],
    );
  }
}

class _ApiBlock extends StatelessWidget {
  const _ApiBlock({required this.title, required this.hint, this.footer, this.extra, required this.child});

  final String title;
  final String hint;
  final String? footer;
  final Widget? extra;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final t = Theme.of(context).textTheme;

    return Padding(
      padding: const EdgeInsets.only(bottom: 22),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: t.titleSmall?.copyWith(fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          Text(hint, style: t.bodySmall?.copyWith(height: 1.35)),
          const SizedBox(height: 10),
          child,
          if (footer != null) ...[const SizedBox(height: 8), SelectableText(footer!, style: t.bodySmall?.copyWith(fontFamily: 'monospace', fontSize: 11))],
          if (extra != null) ...[const SizedBox(height: 10), extra!],
        ],
      ),
    );
  }
}
