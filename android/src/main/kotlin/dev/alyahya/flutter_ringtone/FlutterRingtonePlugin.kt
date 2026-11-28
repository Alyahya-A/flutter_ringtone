package dev.alyahya.flutter_ringtone

import android.Manifest
import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import io.flutter.plugin.common.PluginRegistry.ActivityResultListener
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

class FlutterRingtonePlugin : FlutterPlugin, MethodCallHandler, ActivityAware {

    private lateinit var channel: MethodChannel
    private var previewEventChannel: EventChannel? = null

    // Set while Dart listens to FlutterRingtone.previewEvents.
    private var previewEventSink: EventChannel.EventSink? = null

    private var previewPositionChannel: EventChannel? = null

    // Set while Dart listens to FlutterRingtone.previewPositions.
    private var previewPositionSink: EventChannel.EventSink? = null

    // From the engine, so copy, list and preview also work with no activity,
    // for example on a background engine. Only pick needs an activity.
    private var appContext: Context? = null
    private var activity: Activity? = null
    private var activityBinding: ActivityPluginBinding? = null
    private var pendingPickResult: Result? = null
    private var pickActivityResultListener: ActivityResultListener? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private var previewPlayer: PreviewPlayer? = null

    // Maps a Flutter asset key (as in pubspec.yaml) to its path in the APK.
    private var assetLookup: (String) -> String = { "flutter_assets/$it" }

    // File copies run off the main thread so large files cannot freeze the UI.
    private var ioExecutor: ExecutorService? = null

    // Previews open their sound on their own thread, so a long copy cannot
    // delay a preview.
    private var previewExecutor: ExecutorService? = null

    private fun io(): ExecutorService =
        ioExecutor ?: Executors.newSingleThreadExecutor().also { ioExecutor = it }

    private fun previewPlayer(context: Context): PreviewPlayer =
        previewPlayer ?: PreviewPlayer(
            mainHandler,
            Executors.newSingleThreadExecutor().also { previewExecutor = it },
            AndroidPreviewBackend(context, assetLookup),
            onEvent = { state, uri -> sendPreviewEvent(state, uri) },
            onPosition = { uri, position, duration ->
                previewPositionSink?.success(previewPosition(uri, position, duration))
            },
        ).also {
            it.positionUpdates = previewPositionSink != null
            previewPlayer = it
        }

    // Called on the main thread, as EventSink requires.
    private fun sendPreviewEvent(state: String, uri: String) {
        previewEventSink?.success(previewEvent(state, uri))
    }

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        appContext = binding.applicationContext
        val assets = binding.flutterAssets
        assetLookup = { key -> assets.getAssetFilePathByName(key) }
        channel = MethodChannel(binding.binaryMessenger, "flutter_ringtone")
        channel.setMethodCallHandler(this)
        previewEventChannel = EventChannel(binding.binaryMessenger, PREVIEW_EVENTS_CHANNEL).also {
            it.setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    previewEventSink = events
                }

                override fun onCancel(arguments: Any?) {
                    previewEventSink = null
                }
            })
        }
        previewPositionChannel = EventChannel(binding.binaryMessenger, PREVIEW_POSITION_CHANNEL).also {
            it.setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    previewPositionSink = events
                    previewPlayer?.positionUpdates = events != null
                }

                override fun onCancel(arguments: Any?) {
                    previewPositionSink = null
                    previewPlayer?.positionUpdates = false
                }
            })
        }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
        stopCurrentPreview()
        previewPlayer = null
        previewEventChannel?.setStreamHandler(null)
        previewEventChannel = null
        previewEventSink = null
        previewPositionChannel?.setStreamHandler(null)
        previewPositionChannel = null
        previewPositionSink = null
        appContext = null
        ioExecutor?.shutdown()
        ioExecutor = null
        previewExecutor?.shutdown()
        previewExecutor = null
    }

    private fun context(): Context? = appContext ?: activity?.applicationContext

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activity = binding.activity
        activityBinding = binding
        registerPickResultListener(binding)
    }

    override fun onDetachedFromActivityForConfigChanges() {
        removePickResultListener()
        activity = null
        activityBinding = null
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
        activity = binding.activity
        activityBinding = binding
        registerPickResultListener(binding)
    }

    override fun onDetachedFromActivity() {
        removePickResultListener()
        activity = null
        activityBinding = null
        stopCurrentPreview()
    }

    private fun registerPickResultListener(binding: ActivityPluginBinding) {
        removePickResultListener()
        val listener = ActivityResultListener { requestCode, resultCode, data ->
            if (requestCode == PICK_RINGTONE_REQUEST && pendingPickResult != null) {
                handlePickResult(resultCode, data)
                true
            } else {
                false
            }
        }
        pickActivityResultListener = listener
        binding.addActivityResultListener(listener)
    }

    private fun removePickResultListener() {
        val binding = activityBinding
        val listener = pickActivityResultListener
        if (binding != null && listener != null) {
            binding.removeActivityResultListener(listener)
        }
        pickActivityResultListener = null
    }

    override fun onMethodCall(call: MethodCall, result: Result) {
        when (call.method) {
            "pickRingtone" -> pickRingtone(call, result)
            "copyRingtoneToStorage" -> copyRingtoneToStorage(call, result)
            "playPreview" -> playPreview(call, result)
            "stopPreview" -> stopPreview(result)
            "isPreviewPlaying" -> result.success(previewPlayer?.isPlaying == true)
            "pausePreview" -> previewControl(result) { it.pause() }
            "resumePreview" -> previewControl(result) { it.resume() }
            "seekPreview" -> {
                val position = previewPositionMs(call.argument<Number>("position"))
                previewControl(result) { it.seekTo(position) }
            }
            "getRingtones" -> getRingtones(call, result)
            "getDefault" -> getDefault(call, result)
            else -> result.notImplemented()
        }
    }

    private fun pickRingtone(call: MethodCall, result: Result) {
        val act = activity
        if (act == null) {
            result.success(null)
            return
        }

        // A second pick while one is still open would orphan the first Dart
        // future forever. Complete it as cancelled before starting the new one.
        pendingPickResult?.success(null)
        pendingPickResult = null

        val includeAlarms = call.argument<Boolean>("includeAlarms") ?: true
        val includeRingtones = call.argument<Boolean>("includeRingtones") ?: true
        val includeNotifications = call.argument<Boolean>("includeNotifications") ?: false
        val hideSilent = call.argument<Boolean>("hideSilent") ?: true
        val hideDefault = call.argument<Boolean>("hideDefault") ?: false
        val existingUri = call.argument<String>("existingUri")
        val title = call.argument<String>("title")

        var type = 0
        if (includeAlarms) type = type or RingtoneManager.TYPE_ALARM
        if (includeRingtones) type = type or RingtoneManager.TYPE_RINGTONE
        if (includeNotifications) type = type or RingtoneManager.TYPE_NOTIFICATION
        if (type == 0) type = RingtoneManager.TYPE_RINGTONE

        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, !hideSilent)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, !hideDefault)
            if (existingUri != null) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(existingUri))
            }
            if (title != null) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
            }
        }

        pendingPickResult = result
        try {
            act.startActivityForResult(intent, PICK_RINGTONE_REQUEST)
        } catch (e: Exception) {
            // No picker on this device (e.g. some Android TV builds). Do not
            // keep the result pending, or the next pick would reply to it twice.
            pendingPickResult = null
            result.error("picker_unavailable", e.message ?: e.javaClass.simpleName, null)
        }
    }

    private fun handlePickResult(resultCode: Int, data: Intent?) {
        val result = pendingPickResult
        pendingPickResult = null
        if (result == null) return

        // Replying on the same call stack as onActivityResult can race with the
        // activity resume transaction (TransactionExecutor), causing a stuck
        // Flutter splash on first return from the picker. Defer to next frame.
        mainHandler.post {
            if (resultCode != Activity.RESULT_OK || data == null) {
                result.success(null)
                return@post
            }

            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data.getParcelableExtra(
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                data.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri == null) {
                result.success(null)
                return@post
            }

            val title = getRingtoneTitle(uri)
            result.success(
                mapOf(
                    "uri" to uri.toString(),
                    "title" to (title ?: "Unknown"),
                    "isDefault" to RingtoneManager.isDefault(uri)
                )
            )
        }
    }

    // Ringtone.getTitle exists since API 1, so every supported version gets a title.
    private fun getRingtoneTitle(uri: Uri): String? {
        val context = context() ?: return null
        return try {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)
        } catch (e: Exception) {
            null
        }
    }

    private fun copyRingtoneToStorage(call: MethodCall, result: Result) {
        val uriStr = call.argument<String>("uri") ?: run {
            result.error("invalid_argument", "uri is required", null)
            return
        }
        val fileName = call.argument<String>("fileName")
        val requestedBaseName = fileName?.let { baseNameFor(it) }
        if (fileName != null && requestedBaseName == null) {
            result.error("invalid_argument", "fileName must be a plain name without '/' or '\\'", null)
            return
        }

        val context = context() ?: run {
            result.success(null)
            return
        }

        io().execute {
            var outFile: File? = null
            try {
                val uri = resolveDefaultUri(context, Uri.parse(uriStr))
                val contentResolver = context.contentResolver

                val mimeType = contentResolver.getType(uri)
                    ?: queryString(context, uri, MediaStore.MediaColumns.MIME_TYPE)
                val displayName = queryString(context, uri, OpenableColumns.DISPLAY_NAME)
                val ext = extensionFor(mimeType, displayName) {
                    MimeTypeMap.getSingleton().getExtensionFromMimeType(it)
                }

                val baseName = requestedBaseName
                    ?: "ringtone_${Math.abs(uri.hashCode())}_${System.currentTimeMillis()}"
                val ringtonesDir = File(context.filesDir, "ringtones")
                if (!ringtonesDir.exists()) {
                    ringtonesDir.mkdirs()
                }

                val target = File(ringtonesDir, "$baseName.$ext")
                outFile = target
                val input = contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("Could not open $uriStr for reading")
                input.use { stream ->
                    FileOutputStream(target).use { output ->
                        stream.copyTo(output)
                    }
                }
                val path = target.absolutePath
                mainHandler.post { result.success(path) }
            } catch (e: Exception) {
                // Never leave a partial file behind: callers must not get a path
                // to something that cannot be played.
                outFile?.let { runCatching { it.delete() } }
                val message = e.message ?: e.javaClass.simpleName
                mainHandler.post { result.error("copy_failed", message, null) }
            }
        }
    }

    // The picker's *Default* entry is an alias (content://settings/system/...)
    // that newer Android versions refuse to open as a file. Copy the sound it
    // currently points to instead.
    private fun resolveDefaultUri(context: Context, uri: Uri): Uri {
        if (!RingtoneManager.isDefault(uri)) return uri
        val type = RingtoneManager.getDefaultType(uri)
        if (type == -1) return uri
        return RingtoneManager.getActualDefaultRingtoneUri(context, type) ?: uri
    }

    // One column of the first row, or null when the provider does not have it.
    private fun queryString(context: Context, uri: Uri, column: String): String? = try {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    private fun playPreview(call: MethodCall, result: Result) {
        val context = context() ?: run {
            result.success(null)
            return
        }

        val uriStr = call.argument<String>("uri") ?: run {
            result.success(null)
            return
        }
        val request = PreviewPlayer.Request(
            uri = uriStr,
            volume = previewVolume(call.argument<Double>("volume")),
            usage = usageFor(call.argument<String>("usage")),
            loop = call.argument<Boolean>("loop") ?: false,
            vibration = previewVibration(
                call.argument<Boolean>("vibrate") ?: false,
                call.argument<List<Number>>("vibrationPattern"),
            ),
        )

        // Preview is best-effort: the future completes once the sound plays,
        // or when it cannot be played, is replaced or is stopped. Never twice.
        var replied = false
        val reply = {
            if (!replied) {
                replied = true
                result.success(null)
            }
        }
        try {
            previewPlayer(context).play(request, reply)
        } catch (e: Exception) {
            reply()
        }
    }

    private fun stopCurrentPreview() {
        try {
            previewPlayer?.stop()
        } catch (e: Exception) {
            // Ignore
        }
    }

    // Pause, resume and seek: best-effort, always reply once.
    private fun previewControl(result: Result, action: (PreviewPlayer) -> Unit) {
        try {
            previewPlayer?.let(action)
        } catch (e: Exception) {
            // Ignore
        }
        result.success(null)
    }

    private fun stopPreview(result: Result) {
        stopCurrentPreview()
        result.success(null)
    }

    // The sound the device uses now for a type. Reads Settings.System and the
    // sound's title: no permission needed, done off the main thread.
    private fun getDefault(call: MethodCall, result: Result) {
        val type = ringtoneTypeFor(call.argument<String>("type")) ?: run {
            result.error("invalid_argument", "type must be alarm, ringtone or notification", null)
            return
        }
        val context = context() ?: run {
            result.success(null)
            return
        }
        try {
            io().execute {
                val sound = try {
                    RingtoneManager.getActualDefaultRingtoneUri(context, type)?.let { uri ->
                        val title = queryString(context, uri, MediaStore.MediaColumns.TITLE)
                            ?: getRingtoneTitle(uri)
                        defaultSound(uri.toString(), title)
                    }
                } catch (e: Exception) {
                    null
                }
                mainHandler.post { result.success(sound) }
            }
        } catch (e: Exception) {
            result.success(null)
        }
    }

    private fun getRingtones(call: MethodCall, result: Result) {
        val context = context() ?: run {
            result.success(emptyList<Map<String, Any>>())
            return
        }

        val alarms = call.argument<Boolean>("alarms") ?: true
        val ringtones = call.argument<Boolean>("ringtones") ?: true
        val notifications = call.argument<Boolean>("notifications") ?: false

        var type = 0
        if (alarms) type = type or RingtoneManager.TYPE_ALARM
        if (ringtones) type = type or RingtoneManager.TYPE_RINGTONE
        if (notifications) type = type or RingtoneManager.TYPE_NOTIFICATION
        if (type == 0) type = RingtoneManager.TYPE_RINGTONE

        try {
            // Built from an Activity, RingtoneManager uses managed queries the
            // activity requeries on restart, which throws once the cursor is
            // closed. The application context gives a plain cursor we own.
            val manager = RingtoneManager(context)
            manager.setType(type)
            val cursor = manager.cursor ?: run {
                result.success(emptyList<Map<String, Any>>())
                return
            }

            val seenUris = mutableSetOf<String>()
            val items = mutableListOf<Map<String, Any>>()

            try {
                while (cursor.moveToNext()) {
                    val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                    if (uri in seenUris) continue
                    seenUris.add(uri)

                    val id = cursor.getLong(RingtoneManager.ID_COLUMN_INDEX)
                    val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: "Unknown"
                    items.add(ringtoneItem(id, uri, title))
                }
            } finally {
                cursor.close()
            }

            items.sortBy { it["title"] as String }
            result.success(items)
        } catch (e: Exception) {
            result.success(emptyList<Map<String, Any>>())
        }
    }

    companion object {
        private const val PICK_RINGTONE_REQUEST = 9001

        /** Event channel for preview state changes (FlutterRingtone.previewEvents). */
        internal const val PREVIEW_EVENTS_CHANNEL = "flutter_ringtone/preview_events"

        /** Event channel for preview positions (FlutterRingtone.previewPositions). */
        internal const val PREVIEW_POSITION_CHANNEL = "flutter_ringtone/preview_position"

        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "ogg", "oga", "opus", "m4a", "m4r", "aac", "flac", "wav", "amr",
            "mid", "midi", "mka", "3gp",
        )

        private val SAFE_EXTENSION = Regex("[a-z0-9]{1,8}")

        internal val UNSAFE_FILE_CHARS = Regex("[^A-Za-z0-9._-]")

        // The usual audio types, with the extension people expect. MimeTypeMap
        // gives "oga" for audio/ogg on Android 16, for example.
        private val COMMON_EXTENSIONS = mapOf(
            "audio/ogg" to "ogg", "application/ogg" to "ogg", "audio/vorbis" to "ogg",
            "audio/mpeg" to "mp3", "audio/mp3" to "mp3",
            "audio/mp4" to "m4a", "audio/x-m4a" to "m4a", "audio/m4a" to "m4a",
            "audio/aac" to "aac", "audio/x-aac" to "aac",
            "audio/flac" to "flac", "audio/x-flac" to "flac",
            "audio/wav" to "wav", "audio/x-wav" to "wav", "audio/wave" to "wav",
            "audio/amr" to "amr", "audio/opus" to "opus",
            "audio/midi" to "mid", "audio/x-midi" to "mid", "audio/sp-midi" to "mid",
        )

        /**
         * The extension for a copied sound, in this order: the source file's own
         * audio extension ([displayName]), the usual one for [mimeType], what
         * Android's MimeTypeMap says ([lookup], for less common formats), and
         * finally mp3.
         */
        internal fun extensionFor(
            mimeType: String?,
            displayName: String?,
            lookup: (String) -> String?,
        ): String {
            val fromName = displayName?.substringAfterLast('.', "")?.lowercase()
            if (fromName != null && fromName in AUDIO_EXTENSIONS) return fromName

            val mime = mimeType?.substringBefore(';')?.trim()?.lowercase()
            if (mime.isNullOrEmpty()) return "mp3"
            COMMON_EXTENSIONS[mime]?.let { return it }
            val fromSystem = runCatching { lookup(mime) }.getOrNull()?.lowercase()
            if (fromSystem != null && SAFE_EXTENSION.matches(fromSystem)) return fromSystem
            return "mp3"
        }

        /**
         * One getRingtones row for Dart. The id stays a Long: MediaStore row ids
         * are 64-bit, and the codec sends a Long as a Dart int without loss.
         */
        internal fun ringtoneItem(id: Long, uri: String, title: String): Map<String, Any> =
            mapOf("id" to id, "uri" to uri, "title" to title)

        /** The RingtoneManager type for a RingtoneType name, or null for an unknown name. */
        internal fun ringtoneTypeFor(name: String?): Int? = when (name) {
            "alarm" -> RingtoneManager.TYPE_ALARM
            "ringtone" -> RingtoneManager.TYPE_RINGTONE
            "notification" -> RingtoneManager.TYPE_NOTIFICATION
            else -> null
        }

        /** The getDefault reply: the sound's own uri (not the Default alias) and its title. */
        internal fun defaultSound(uri: String, title: String?): Map<String, Any> =
            mapOf("uri" to uri, "title" to (title ?: "Unknown"), "isDefault" to false)

        /** One preview event for Dart: the new state and the sound's uri. */
        internal fun previewEvent(state: String, uri: String): Map<String, Any> =
            mapOf("state" to state, "uri" to uri)

        /** One preview position for Dart, in milliseconds (duration -1 when unknown). */
        internal fun previewPosition(uri: String, position: Int, duration: Int): Map<String, Any> =
            mapOf("uri" to uri, "position" to position, "duration" to duration)

        /** A seek position from Dart in milliseconds, kept between 0 and Int.MAX_VALUE. */
        internal fun previewPositionMs(position: Number?): Int =
            (position?.toLong() ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        /** Wait 0 ms, vibrate 800 ms, wait 800 ms, then again. */
        internal val DEFAULT_VIBRATION = listOf(0L, 800L, 800L)

        /**
         * The vibration pattern from Dart (milliseconds), or null for none.
         * No pattern means [DEFAULT_VIBRATION]; negative times count as 0; a
         * pattern that never vibrates means no vibration.
         */
        internal fun previewVibration(vibrate: Boolean, pattern: List<Number>?): List<Long>? {
            if (!vibrate) return null
            if (pattern.isNullOrEmpty()) return DEFAULT_VIBRATION
            val timings = pattern.map { it.toLong().coerceAtLeast(0L) }
            val vibrates = timings.filterIndexed { i, _ -> i % 2 == 1 }.any { it > 0 }
            return if (vibrates) timings else null
        }

        /** The preview volume from Dart, kept between 0 and 1 (1 when missing). */
        internal fun previewVolume(volume: Double?): Float {
            val value = volume?.toFloat() ?: return 1f
            if (value.isNaN()) return 1f
            return value.coerceIn(0f, 1f)
        }

        /** The AudioAttributes usage for a RingtonePreviewUsage name (alarm by default). */
        internal fun usageFor(name: String?): Int = when (name) {
            "ringtone" -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
            "notification" -> AudioAttributes.USAGE_NOTIFICATION
            "media" -> AudioAttributes.USAGE_MEDIA
            else -> AudioAttributes.USAGE_ALARM
        }

        /**
         * The file name to write, without extension: a trailing audio extension
         * is dropped (the real one comes from the MIME type). Returns null for
         * names that would leave the ringtones folder or are empty.
         */
        internal fun baseNameFor(fileName: String): String? {
            val name = fileName.trim()
            if (name.contains('/') || name.contains('\\')) return null
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0 && name.substring(dot + 1).lowercase() in AUDIO_EXTENSIONS) {
                name.substring(0, dot)
            } else {
                name
            }
            if (base.isEmpty() || base == "." || base == "..") return null
            return base
        }
    }
}

/**
 * Plays one preview at a time with [MediaPlayer], so the volume works on every
 * Android version. A sound the app cannot open itself (for example a custom
 * ringtone in shared storage) falls back to the system [android.media.Ringtone],
 * which plays it from the system process like earlier versions of the plugin.
 *
 * Every method runs on the main thread. Sounds are opened on [executor];
 * MediaPlayer callbacks arrive on the main looper. [onEvent] gets the state
 * changes (see [State]) with the uri of the sound, on the main thread.
 * [onPosition] gets the position and length in milliseconds (length -1 when
 * unknown) while [positionUpdates] is on: every [POSITION_INTERVAL_MS] while
 * playing, and after a pause or a seek. Sounds played by the system Ringtone
 * cannot pause, seek or report a position.
 * [clock] is in milliseconds (uptime), replaced in unit tests.
 */
internal class PreviewPlayer(
    private val mainHandler: Handler,
    private val executor: Executor,
    private val backend: Backend,
    private val onEvent: (state: String, uri: String) -> Unit = { _, _ -> },
    private val onPosition: (uri: String, position: Int, duration: Int) -> Unit = { _, _, _ -> },
    private val clock: () -> Long = { SystemClock.uptimeMillis() },
) {
    /**
     * What to play: [volume] from 0 to 1, [usage] an AudioAttributes usage,
     * [loop] to play again from the start until stopped, and [vibration]
     * (null for none): a repeating pattern of wait and vibrate times in
     * milliseconds, like Vibrator.vibrate(long[], int).
     */
    internal data class Request(
        val uri: String,
        val volume: Float,
        val usage: Int,
        val loop: Boolean = false,
        val vibration: List<Long>? = null,
    )

    /** The state names sent to Dart, matching RingtonePreviewState. */
    internal object State {
        const val STARTED = "started"
        const val PAUSED = "paused"
        const val STOPPED = "stopped"
        const val COMPLETED = "completed"
    }

    /** The Android side, swapped for fakes in unit tests. */
    internal interface Backend {
        fun newPlayer(): MediaPlayer

        /** Runs on the executor. Sets the audio attributes and the data source; throws when the app cannot open the sound. */
        fun setSource(player: MediaPlayer, request: Request)

        /** Runs on the executor. The system Ringtone for [request], or null. */
        fun systemSound(request: Request): SystemSound?

        /** Whether the app may vibrate (it declares the VIBRATE permission). */
        fun canVibrate(): Boolean

        /** Starts [pattern], repeating until [cancelVibration]. */
        fun vibrate(pattern: List<Long>, usage: Int)

        fun cancelVibration()
    }

    /** A sound played by the system Ringtone. */
    internal interface SystemSound {
        fun play()
        fun stop()
        val isPlaying: Boolean
    }

    private class Session(val request: Request, var done: (() -> Unit)?) {
        var player: MediaPlayer? = null
        var system: SystemSound? = null
        var triedSystem = false
        var started = false
        var paused = false
        var vibrating = false

        // A seek asked for while the sound was still opening.
        var pendingSeek: Int? = null

        fun reply() {
            val callback = done ?: return
            done = null
            callback()
        }
    }

    private var session: Session? = null

    /** Whether a preview is playing right now (not paused). */
    val isPlaying: Boolean
        get() = session?.let { it.started && !it.paused } == true

    /** Whether [onPosition] gets updates. Turned on while Dart listens. */
    var positionUpdates = false
        set(value) {
            field = value
            if (value) {
                reportPosition()
                startTicker()
            }
        }

    private var ticking = false
    private val tick = object : Runnable {
        override fun run() {
            ticking = false
            if (!canTick()) return
            reportPosition()
            scheduleTick()
        }
    }

    private fun canTick() = positionUpdates && isPlaying && session?.player != null

    private fun startTicker() {
        if (!ticking && canTick()) scheduleTick()
    }

    private fun scheduleTick() {
        ticking = true
        mainHandler.postDelayed(tick, POSITION_INTERVAL_MS)
    }

    private fun reportPosition() {
        if (!positionUpdates) return
        val s = session ?: return
        val player = s.player ?: return
        if (!s.started) return
        val position = runCatching { player.currentPosition }.getOrNull() ?: return
        val duration = runCatching { player.duration }.getOrDefault(-1)
        onPosition(s.request.uri, position, duration)
    }

    /**
     * Stops the current preview and plays [request]. [done] runs once: when
     * the sound plays, or when it cannot be played, is replaced or is stopped.
     */
    fun play(request: Request, done: () -> Unit) {
        stop()
        val s = Session(request, done)
        session = s
        open(s, systemOnly = false)
    }

    /** Stops the current preview, if any. */
    fun stop() {
        session?.let { end(it, State.STOPPED) }
    }

    /** Pauses the playing preview. Does nothing for the system Ringtone. */
    fun pause() {
        val s = session ?: return
        val player = s.player ?: return
        if (!s.started || s.paused) return
        try {
            player.pause()
        } catch (e: IllegalStateException) {
            return
        }
        s.paused = true
        stopVibration(s)
        onEvent(State.PAUSED, s.request.uri)
        reportPosition()
    }

    /** Resumes a paused preview where it was paused. */
    fun resume() {
        val s = session ?: return
        val player = s.player ?: return
        if (!s.paused) return
        try {
            player.start()
        } catch (e: IllegalStateException) {
            return
        }
        s.paused = false
        started(s)
    }

    /**
     * Moves the preview to [positionMs] from the start, playing or paused.
     * A seek while the sound is still opening applies when it starts.
     * Does nothing for the system Ringtone.
     */
    fun seekTo(positionMs: Int) {
        val s = session ?: return
        val target = positionMs.coerceAtLeast(0)
        val player = s.player
        if (!s.started) {
            if (s.system == null) s.pendingSeek = target
            return
        }
        if (player == null) return
        try {
            player.seekTo(target)
        } catch (e: IllegalStateException) {
            // Not seekable in this state.
        }
    }

    private fun open(s: Session, systemOnly: Boolean) {
        try {
            executor.execute {
                var player: MediaPlayer? = null
                if (!systemOnly) {
                    try {
                        player = backend.newPlayer()
                        backend.setSource(player, s.request)
                    } catch (e: Exception) {
                        player?.let { release(it) }
                        player = null
                    }
                }
                val system = if (player == null) {
                    try {
                        backend.systemSound(s.request)
                    } catch (e: Exception) {
                        null
                    }
                } else {
                    null
                }
                val opened = player
                mainHandler.post { onOpened(s, opened, system) }
            }
        } catch (e: RejectedExecutionException) {
            end(s, State.STOPPED)
        }
    }

    private fun onOpened(s: Session, player: MediaPlayer?, system: SystemSound?) {
        if (s !== session) {
            // Replaced or stopped while opening: that already replied.
            player?.let { release(it) }
            system?.let { runCatching { it.stop() } }
            return
        }
        if (player == null) s.triedSystem = true
        when {
            player != null -> prepare(s, player)
            system != null -> {
                s.system = system
                try {
                    system.play()
                } catch (e: Exception) {
                    end(s, State.STOPPED)
                    return
                }
                started(s)
                watchSystemSound(s, system, clock())
            }
            else -> end(s, State.STOPPED)
        }
    }

    private fun prepare(s: Session, player: MediaPlayer) {
        s.player = player
        player.setOnPreparedListener {
            if (s !== session) return@setOnPreparedListener
            try {
                s.pendingSeek?.let { position -> it.seekTo(position) }
                s.pendingSeek = null
                it.start()
            } catch (e: IllegalStateException) {
                fallBack(s)
                return@setOnPreparedListener
            }
            started(s)
        }
        player.setOnCompletionListener {
            if (s === session) end(s, State.COMPLETED)
        }
        player.setOnSeekCompleteListener {
            if (s === session) reportPosition()
        }
        player.setOnErrorListener { _, _, _ ->
            if (s === session) {
                if (s.started) end(s, State.STOPPED) else fallBack(s)
            }
            true
        }
        try {
            player.setVolume(s.request.volume, s.request.volume)
            // A looping MediaPlayer never reports completion.
            player.isLooping = s.request.loop
            player.prepareAsync()
        } catch (e: IllegalStateException) {
            fallBack(s)
        }
    }

    // Playing now: first start, or resumed after a pause.
    private fun started(s: Session) {
        s.started = true
        startVibration(s)
        onEvent(State.STARTED, s.request.uri)
        s.reply()
        reportPosition()
        startTicker()
    }

    // The system Ringtone has no completion callback: check it while it plays.
    // Its remote player can report "not playing" for a moment right after
    // play(), so a stop only counts once it was seen playing, or after a grace
    // period. A looping preview starts again instead of completing (Ringtone
    // can loop by itself only from API 28).
    private fun watchSystemSound(s: Session, system: SystemSound, since: Long) {
        var seenPlaying = false
        var playingSince = since
        val check = object : Runnable {
            override fun run() {
                if (s !== session || s.system !== system) return
                val playing = runCatching { system.isPlaying }.getOrDefault(false)
                if (playing) seenPlaying = true
                val graceOver = clock() - playingSince >= SYSTEM_SOUND_GRACE_MS
                if (!playing && (seenPlaying || graceOver)) {
                    if (!s.request.loop) {
                        end(s, State.COMPLETED)
                        return
                    }
                    try {
                        system.play()
                    } catch (e: Exception) {
                        end(s, State.STOPPED)
                        return
                    }
                    seenPlaying = false
                    playingSince = clock()
                }
                mainHandler.postDelayed(this, SYSTEM_SOUND_POLL_MS)
            }
        }
        mainHandler.postDelayed(check, SYSTEM_SOUND_POLL_MS)
    }

    // MediaPlayer could not play the sound: try the system Ringtone once.
    private fun fallBack(s: Session) {
        s.player?.let { release(it) }
        s.player = null
        if (s.triedSystem) {
            end(s, State.STOPPED)
        } else {
            s.triedSystem = true
            open(s, systemOnly = true)
        }
    }

    // Without the VIBRATE permission in the app's manifest, vibration is
    // silently left out: the plugin itself does not declare it.
    private fun startVibration(s: Session) {
        val pattern = s.request.vibration ?: return
        if (s.vibrating) return
        try {
            if (!backend.canVibrate()) return
            backend.vibrate(pattern, s.request.usage)
            s.vibrating = true
        } catch (e: Exception) {
            // Best-effort, like the preview itself.
        }
    }

    private fun stopVibration(s: Session) {
        if (!s.vibrating) return
        s.vibrating = false
        runCatching { backend.cancelVibration() }
    }

    // Ends a session. [state] is reported only if the sound had started.
    private fun end(s: Session, state: String) {
        stopVibration(s)
        s.player?.let { release(it) }
        s.player = null
        s.system?.let { runCatching { it.stop() } }
        s.system = null
        if (session === s) session = null
        if (s.started) {
            s.started = false
            s.paused = false
            onEvent(state, s.request.uri)
        }
        s.reply()
    }

    private fun release(player: MediaPlayer) {
        runCatching { player.setOnPreparedListener(null) }
        runCatching { player.setOnCompletionListener(null) }
        runCatching { player.setOnErrorListener(null) }
        runCatching { player.setOnSeekCompleteListener(null) }
        runCatching { player.release() }
    }

    internal companion object {
        const val SYSTEM_SOUND_POLL_MS = 250L
        const val SYSTEM_SOUND_GRACE_MS = 2000L
        const val POSITION_INTERVAL_MS = 200L
    }
}

/** Opens preview sounds with the app's own context. */
internal class AndroidPreviewBackend(
    private val context: Context,
    private val assetLookup: (String) -> String,
) : PreviewPlayer.Backend {

    override fun newPlayer(): MediaPlayer = MediaPlayer()

    override fun setSource(player: MediaPlayer, request: PreviewPlayer.Request) {
        player.setAudioAttributes(audioAttributes(request.usage))
        when (val source = PreviewSource.of(request.uri)) {
            is PreviewSource.Asset -> setAssetSource(player, source.key)
            is PreviewSource.File -> FileInputStream(File(source.path)).use { player.setDataSource(it.fd) }
            PreviewSource.Other -> setUriSource(player, request.uri)
        }
    }

    private fun setUriSource(player: MediaPlayer, uriString: String) {
        val uri = Uri.parse(uriString)
        if (uri.scheme == ContentResolver.SCHEME_CONTENT && !RingtoneManager.isDefault(uri)) {
            val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
                ?: throw IOException("Could not open $uriString")
            afd.use {
                if (it.declaredLength < 0) {
                    player.setDataSource(it.fileDescriptor)
                } else {
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.declaredLength)
                }
            }
        } else {
            // The picker's Default entry (content://settings/...) and other
            // schemes: MediaPlayer resolves Default to the current sound.
            player.setDataSource(context, uri)
        }
    }

    // Flutter assets are usually stored uncompressed (audio types are), so
    // MediaPlayer can read them straight from the APK. A compressed one is
    // copied to the cache folder first.
    private fun setAssetSource(player: MediaPlayer, key: String) {
        val path = assetLookup(key)
        try {
            context.assets.openFd(path).use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            return
        } catch (e: IOException) {
            // Compressed in the APK (or missing: then the copy fails too).
        }
        FileInputStream(assetCopy(path)).use { player.setDataSource(it.fd) }
    }

    // Copies are named after the app version, so an app update with a new
    // sound under the same name never plays an old copy.
    private fun assetCopy(path: String): File {
        val dir = File(context.cacheDir, "flutter_ringtone_assets")
        if (!dir.exists()) dir.mkdirs()
        val version = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)
        val prefix = "${version}_"
        dir.listFiles()?.filter { !it.name.startsWith(prefix) }?.forEach { runCatching { it.delete() } }
        val file = File(dir, prefix + path.replace(FlutterRingtonePlugin.UNSAFE_FILE_CHARS, "_"))
        if (file.length() > 0L) return file
        val partial = File(dir, file.name + ".partial")
        try {
            context.assets.open(path).use { input ->
                FileOutputStream(partial).use { input.copyTo(it) }
            }
            if (!partial.renameTo(file)) throw IOException("Could not cache asset $path")
        } finally {
            if (partial.exists()) runCatching { partial.delete() }
        }
        return file
    }

    override fun systemSound(request: PreviewPlayer.Request): PreviewPlayer.SystemSound? {
        // Ringtone cannot read app assets or the app's own files: for those,
        // it would play Android's fallback ring instead.
        if (PreviewSource.of(request.uri) != PreviewSource.Other) return null
        val ringtone = RingtoneManager.getRingtone(context, Uri.parse(request.uri)) ?: return null
        ringtone.audioAttributes = audioAttributes(request.usage)
        // Ringtone.setVolume exists only from API 28; calling it earlier
        // throws NoSuchMethodError, which is not an Exception.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.volume = request.volume
            ringtone.isLooping = request.loop
        }
        return object : PreviewPlayer.SystemSound {
            override fun play() = ringtone.play()
            override fun stop() = ringtone.stop()
            override val isPlaying: Boolean
                get() = ringtone.isPlaying
        }
    }

    override fun canVibrate(): Boolean =
        context.checkPermission(Manifest.permission.VIBRATE, Process.myPid(), Process.myUid()) ==
            PackageManager.PERMISSION_GRANTED

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    // The usage lets the vibration follow the same settings as the sound
    // (for example alarm vibration).
    override fun vibrate(pattern: List<Long>, usage: Int) {
        val vibrator = vibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val timings = pattern.toLongArray()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            vibrator.vibrate(VibrationEffect.createWaveform(timings, 0), audioAttributes(usage))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, 0, audioAttributes(usage))
        }
    }

    override fun cancelVibration() {
        vibrator()?.cancel()
    }

    // Plays the preview on the same stream the real sound will use.
    private fun audioAttributes(usage: Int): AudioAttributes = AudioAttributes.Builder()
        .setUsage(usage)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
}

/** Where a preview sound comes from, by the form of its uri. */
internal sealed class PreviewSource {
    /** `asset:///<key>`: a Flutter asset, [key] as in pubspec.yaml. */
    data class Asset(val key: String) : PreviewSource()

    /** `file:///<path>` or an absolute path. */
    data class File(val path: String) : PreviewSource()

    /** Anything else (`content://`, `android.resource://`, `http://`...): opened as a uri. */
    object Other : PreviewSource()

    companion object {
        fun of(uri: String): PreviewSource = when {
            uri.startsWith(ASSET_SCHEME) -> {
                val key = uri.substring(ASSET_SCHEME.length).trimStart('/')
                if (key.isEmpty()) Other else Asset(key)
            }
            uri.startsWith(FILE_SCHEME) -> {
                val path = runCatching { java.net.URI(uri).path }.getOrNull()
                    ?: uri.substring(FILE_SCHEME.length)
                if (path.isEmpty()) Other else File(path)
            }
            uri.startsWith("/") -> File(uri)
            else -> Other
        }

        private const val ASSET_SCHEME = "asset:"
        private const val FILE_SCHEME = "file://"
    }
}
