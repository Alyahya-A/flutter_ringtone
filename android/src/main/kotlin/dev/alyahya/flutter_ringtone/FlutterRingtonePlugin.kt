package dev.alyahya.flutter_ringtone

import android.app.Activity
import android.content.ContentResolver
import android.content.Intent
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
import java.io.InputStream

class FlutterRingtonePlugin : FlutterPlugin, MethodCallHandler, ActivityAware {

    private lateinit var channel: MethodChannel
    private var activity: Activity? = null
    private var activityBinding: ActivityPluginBinding? = null
    private var pendingPickResult: Result? = null
    private var pickActivityResultListener: ActivityResultListener? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentRingtone: Ringtone? = null

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel = MethodChannel(binding.binaryMessenger, "flutter_ringtone")
        channel.setMethodCallHandler(this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel.setMethodCallHandler(null)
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

        val includeAlarms = call.argument<Boolean>("includeAlarms") ?: true
        val includeRingtones = call.argument<Boolean>("includeRingtones") ?: true
        val includeNotifications = call.argument<Boolean>("includeNotifications") ?: false
        val hideSilent = call.argument<Boolean>("hideSilent") ?: true
        val hideDefault = call.argument<Boolean>("hideDefault") ?: false

        var type = 0
        if (includeAlarms) type = type or RingtoneManager.TYPE_ALARM
        if (includeRingtones) type = type or RingtoneManager.TYPE_RINGTONE
        if (includeNotifications) type = type or RingtoneManager.TYPE_NOTIFICATION
        if (type == 0) type = RingtoneManager.TYPE_RINGTONE

        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, !hideSilent)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, !hideDefault)
        }

        pendingPickResult = result
        act.startActivityForResult(intent, PICK_RINGTONE_REQUEST)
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
                    "title" to (title ?: "Unknown")
                )
            )
        }
    }

    private fun getRingtoneTitle(uri: Uri): String? {
        val act = activity ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ringtone = RingtoneManager.getRingtone(act, uri)
                ringtone.getTitle(act)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun copyRingtoneToStorage(call: MethodCall, result: Result) {
        val act = activity ?: run {
            result.success(null)
            return
        }

        val uriStr = call.argument<String>("uri") ?: run {
            result.success(null)
            return
        }
        val fileName = call.argument<String>("fileName")

        try {
            val uri = Uri.parse(uriStr)
            val contentResolver = act.contentResolver

            val mimeType = contentResolver.getType(uri) ?: "audio/mpeg"
            val ext = mimeToExt(mimeType)

            val baseName = fileName ?: "ringtone_${uri.hashCode()}_${System.currentTimeMillis()}"
            val ringtonesDir = File(act.filesDir, "ringtones")
            if (!ringtonesDir.exists()) {
                ringtonesDir.mkdirs()
            }

            val outFile = File(ringtonesDir, "$baseName.$ext")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            result.success(outFile.absolutePath)
        } catch (e: Exception) {
            result.success(null)
        }
    }

    private fun mimeToExt(mime: String): String = when {
        mime.contains("ogg") -> "ogg"
        mime.contains("m4a") || mime.contains("mp4") -> "m4a"
        mime.contains("wav") -> "wav"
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

        try {
            stopCurrentRingtone()
            val uri = Uri.parse(uriStr)
            val ringtone = RingtoneManager.getRingtone(act, uri)
            currentRingtone = ringtone
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ringtone.volume = volume.toFloat()
            }
            ringtone.play()
        } catch (_: Exception) {
            // Ignore
        }
        result.success(null)
    }

    private fun stopCurrentRingtone() {
        try {
            currentRingtone?.stop()
            currentRingtone = null
        } catch (_: Exception) {
            // Ignore
        }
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
            val manager = RingtoneManager(act)
            manager.setType(type)
            val cursor = manager.cursor ?: run {
                result.success(emptyList<Map<String, Any>>())
                return
            }

            val seenUris = mutableSetOf<String>()
            val items = mutableListOf<Map<String, Any>>()

            while (cursor.moveToNext()) {
                val uri = manager.getRingtoneUri(cursor.position)?.toString() ?: continue
                if (uri in seenUris) continue
                seenUris.add(uri)

                val id = cursor.getLong(RingtoneManager.ID_COLUMN_INDEX)
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: "Unknown"
                items.add(mapOf(
                    "id" to id.toInt(),
                    "uri" to uri,
                    "title" to title
                ))
            }
            cursor.close()

            items.sortBy { it["title"] as String }
            result.success(items)
        } catch (e: Exception) {
            result.success(emptyList<Map<String, Any>>())
        }
    }

    companion object {
        private const val PICK_RINGTONE_REQUEST = 9001
    }
}
