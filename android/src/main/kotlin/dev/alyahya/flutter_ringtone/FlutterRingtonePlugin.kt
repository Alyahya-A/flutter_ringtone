package dev.alyahya.flutter_ringtone

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import io.flutter.plugin.common.PluginRegistry.ActivityResultListener
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FlutterRingtonePlugin : FlutterPlugin, MethodCallHandler, ActivityAware {

    private lateinit var channel: MethodChannel

    // From the engine, so copy, list and preview also work with no activity,
    // for example on a background engine. Only pick needs an activity.
    private var appContext: Context? = null
    private var activity: Activity? = null
    private var activityBinding: ActivityPluginBinding? = null
    private var pendingPickResult: Result? = null
    private var pickActivityResultListener: ActivityResultListener? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private var currentRingtone: Ringtone? = null

    // File copies run off the main thread so large files cannot freeze the UI.
    private var ioExecutor: ExecutorService? = null

    private fun io(): ExecutorService =
        ioExecutor ?: Executors.newSingleThreadExecutor().also { ioExecutor = it }

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        appContext = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, "flutter_ringtone")
        channel.setMethodCallHandler(this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
        stopCurrentRingtone()
        appContext = null
        ioExecutor?.shutdown()
        ioExecutor = null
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
        stopCurrentRingtone()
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
            "getRingtones" -> getRingtones(call, result)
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
        val volume = call.argument<Double>("volume") ?: 1.0
        val usage = when (call.argument<String>("usage")) {
            "ringtone" -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
            "notification" -> AudioAttributes.USAGE_NOTIFICATION
            "media" -> AudioAttributes.USAGE_MEDIA
            else -> AudioAttributes.USAGE_ALARM
        }

        try {
            stopCurrentRingtone()
            val uri = Uri.parse(uriStr)
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: run {
                result.success(null)
                return
            }
            // setAudioAttributes exists since API 21 (our minSdk): play the
            // preview on the same stream the real sound will use.
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            // Ringtone.setVolume exists only from API 28; calling it earlier
            // throws NoSuchMethodError, which is not an Exception.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.volume = volume.toFloat()
            }
            currentRingtone = ringtone
            ringtone.play()
        } catch (e: Exception) {
            // Preview is best-effort.
        }
        result.success(null)
    }

    private fun stopCurrentRingtone() {
        try {
            currentRingtone?.stop()
        } catch (e: Exception) {
            // Ignore
        }
        currentRingtone = null
    }

    private fun stopPreview(result: Result) {
        stopCurrentRingtone()
        result.success(null)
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

        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "ogg", "oga", "opus", "m4a", "m4r", "aac", "flac", "wav", "amr",
            "mid", "midi", "mka", "3gp",
        )

        private val SAFE_EXTENSION = Regex("[a-z0-9]{1,8}")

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
