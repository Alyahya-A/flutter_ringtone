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
        channel = MethodChannel(binding.binaryMessenger, "flutter_ringtone")
        channel.setMethodCallHandler(this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
        ioExecutor?.shutdown()
        ioExecutor = null
    }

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
        val act = activity ?: return null
        return try {
            RingtoneManager.getRingtone(act, uri)?.getTitle(act)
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

        val act = activity ?: run {
            result.success(null)
            return
        }
        val context = act.applicationContext

        io().execute {
            var outFile: File? = null
            try {
                val uri = resolveDefaultUri(context, Uri.parse(uriStr))
                val contentResolver = context.contentResolver

                val mimeType = contentResolver.getType(uri) ?: "audio/mpeg"
                val ext = mimeToExt(mimeType)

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

    private fun mimeToExt(mime: String): String = when {
        mime.contains("ogg") -> "ogg"
        mime.contains("m4a") || mime.contains("mp4") -> "m4a"
        mime.contains("aac") -> "aac"
        mime.contains("flac") -> "flac"
        mime.contains("wav") -> "wav"
        mime.contains("amr") -> "amr"
        else -> "mp3"
    }

    private fun playPreview(call: MethodCall, result: Result) {
        val act = activity
        if (act == null) {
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
            val ringtone = RingtoneManager.getRingtone(act, uri) ?: run {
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
        val act = activity
        if (act == null) {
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
            val manager = RingtoneManager(act.applicationContext)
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

        private val AUDIO_EXTENSIONS = setOf("mp3", "ogg", "m4a", "aac", "flac", "wav", "amr")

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
