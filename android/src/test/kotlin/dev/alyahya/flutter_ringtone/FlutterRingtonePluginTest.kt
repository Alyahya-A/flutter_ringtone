package dev.alyahya.flutter_ringtone

import android.content.Context
import android.media.RingtoneManager
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.mockito.Mockito
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/*
 * JVM unit tests for the paths that need no Android runtime: with no engine
 * and no activity attached, every call must still complete instead of hanging
 * the Dart future.
 *
 * Run from example/android: ./gradlew :flutter_ringtone:testDebugUnitTest
 */
internal class FlutterRingtonePluginTest {

    private fun call(method: String, args: Map<String, Any?>? = null): MethodChannel.Result {
        val result = Mockito.mock(MethodChannel.Result::class.java)
        FlutterRingtonePlugin().onMethodCall(MethodCall(method, args), result)
        return result
    }

    // A plugin on an engine with no activity, like a background engine.
    private fun attachedWithoutActivity(): FlutterRingtonePlugin {
        val binding = Mockito.mock(FlutterPlugin.FlutterPluginBinding::class.java)
        Mockito.`when`(binding.applicationContext).thenReturn(Mockito.mock(Context::class.java))
        Mockito.`when`(binding.binaryMessenger).thenReturn(Mockito.mock(BinaryMessenger::class.java))
        Mockito.`when`(binding.flutterAssets)
            .thenReturn(Mockito.mock(FlutterPlugin.FlutterAssets::class.java))
        return FlutterRingtonePlugin().also { it.onAttachedToEngine(binding) }
    }

    @Test
    fun pickRingtone_onEngineWithoutActivity_returnsNull() {
        val result = Mockito.mock(MethodChannel.Result::class.java)
        attachedWithoutActivity().onMethodCall(MethodCall("pickRingtone", emptyMap<String, Any>()), result)
        Mockito.verify(result).success(null)
    }

    @Test
    fun copyRingtoneToStorage_onEngineWithoutActivity_startsTheCopy() {
        // Without an activity the copy used to reply null right away. Now it
        // runs on the IO thread with the engine's application context.
        val result = Mockito.mock(MethodChannel.Result::class.java)
        attachedWithoutActivity().onMethodCall(
            MethodCall("copyRingtoneToStorage", mapOf("uri" to "content://x")),
            result
        )
        Mockito.verify(result, Mockito.never()).success(null)
    }

    @Test
    fun manifest_declaresNoPermissions() {
        // Vibration is opt-in: apps that want it declare VIBRATE themselves.
        // Gradle runs unit tests from the module folder.
        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("uses-permission"), manifest)
    }

    @Test
    fun unknownMethod_isNotImplemented() {
        Mockito.verify(call("nope")).notImplemented()
    }

    @Test
    fun pickRingtone_withoutActivity_returnsNull() {
        Mockito.verify(call("pickRingtone", emptyMap())).success(null)
    }

    @Test
    fun copyRingtoneToStorage_withoutEngine_returnsNull() {
        Mockito.verify(call("copyRingtoneToStorage", mapOf("uri" to "content://x"))).success(null)
    }

    @Test
    fun copyRingtoneToStorage_rejectsPathInFileName() {
        val result = call("copyRingtoneToStorage", mapOf("uri" to "content://x", "fileName" to "../evil"))
        Mockito.verify(result).error(
            Mockito.eq("invalid_argument"),
            Mockito.anyString(),
            Mockito.isNull()
        )
    }

    @Test
    fun baseNameFor_dropsAudioExtension() {
        assertEquals("alarm", FlutterRingtonePlugin.baseNameFor("alarm.mp3"))
        assertEquals("alarm", FlutterRingtonePlugin.baseNameFor("alarm.OGG"))
        assertEquals("alarm", FlutterRingtonePlugin.baseNameFor("alarm.opus"))
    }

    @Test
    fun baseNameFor_keepsOtherDots() {
        assertEquals("my.tone", FlutterRingtonePlugin.baseNameFor("my.tone"))
        assertEquals(".hidden", FlutterRingtonePlugin.baseNameFor(".hidden"))
    }

    @Test
    fun baseNameFor_rejectsUnsafeNames() {
        assertNull(FlutterRingtonePlugin.baseNameFor("a/b"))
        assertNull(FlutterRingtonePlugin.baseNameFor("a\\b"))
        assertNull(FlutterRingtonePlugin.baseNameFor(".."))
        assertNull(FlutterRingtonePlugin.baseNameFor("   "))
    }

    @Test
    fun ringtoneItem_keepsTheFull64BitId() {
        val id = 5_000_000_000L
        val item = FlutterRingtonePlugin.ringtoneItem(id, "content://media/1", "Alarm")
        assertEquals(id, item["id"])
        assertEquals("content://media/1", item["uri"])
        assertEquals("Alarm", item["title"])
    }

    @Test
    fun extensionFor_keepsTheSourceFileExtension() {
        val none: (String) -> String? = { null }
        assertEquals("ogg", FlutterRingtonePlugin.extensionFor("audio/ogg", "ANDROMEDA.ogg", none))
        assertEquals("opus", FlutterRingtonePlugin.extensionFor(null, "tone.OPUS", none))
    }

    @Test
    fun extensionFor_prefersTheUsualExtensionForCommonTypes() {
        // MimeTypeMap returns "oga" for audio/ogg on Android 16.
        val system: (String) -> String? = { if (it == "audio/ogg") "oga" else null }
        assertEquals("ogg", FlutterRingtonePlugin.extensionFor("audio/ogg", null, system))
        assertEquals("m4a", FlutterRingtonePlugin.extensionFor("audio/mp4", "track", system))
        assertEquals("wav", FlutterRingtonePlugin.extensionFor("Audio/X-WAV; rate=8000", null, system))
    }

    @Test
    fun extensionFor_usesTheSystemMappingForOtherTypes() {
        val system = mapOf("audio/x-matroska" to "mka")
        assertEquals("mka", FlutterRingtonePlugin.extensionFor("audio/x-matroska", null) { system[it] })
    }

    @Test
    fun extensionFor_fallsBackToMp3() {
        assertEquals("mp3", FlutterRingtonePlugin.extensionFor("audio/unknown", "file.bin") { null })
        assertEquals("mp3", FlutterRingtonePlugin.extensionFor(null, null) { null })
        assertEquals("mp3", FlutterRingtonePlugin.extensionFor("audio/x-thing", null) { "../x" })
        assertEquals("mp3", FlutterRingtonePlugin.extensionFor("audio/x-thing", null) { error("boom") })
    }

    @Test
    fun playPreview_withoutEngine_completes() {
        Mockito.verify(call("playPreview", mapOf("uri" to "content://x"))).success(null)
    }

    @Test
    fun stopPreview_completes() {
        Mockito.verify(call("stopPreview")).success(null)
    }

    @Test
    fun isPreviewPlaying_withoutAPreview_isFalse() {
        Mockito.verify(call("isPreviewPlaying")).success(false)
    }

    @Test
    fun previewControls_withoutAPreview_complete() {
        Mockito.verify(call("pausePreview")).success(null)
        Mockito.verify(call("resumePreview")).success(null)
        Mockito.verify(call("seekPreview", mapOf("position" to 1000))).success(null)
    }

    @Test
    fun getDefault_withoutEngine_returnsNull() {
        Mockito.verify(call("getDefault", mapOf("type" to "alarm"))).success(null)
    }

    @Test
    fun getDefault_rejectsAnUnknownType() {
        Mockito.verify(call("getDefault", mapOf("type" to "doorbell"))).error(
            Mockito.eq("invalid_argument"),
            Mockito.anyString(),
            Mockito.isNull()
        )
    }

    @Test
    fun getDefault_onEngineWithoutActivity_readsOffTheMainThread() {
        // The reply comes from the IO thread through the main handler, not
        // right away on the calling thread.
        val result = Mockito.mock(MethodChannel.Result::class.java)
        attachedWithoutActivity().onMethodCall(MethodCall("getDefault", mapOf("type" to "ringtone")), result)
        Mockito.verify(result, Mockito.never()).success(null)
    }

    @Test
    fun ringtoneTypeFor_mapsEveryType() {
        assertEquals(RingtoneManager.TYPE_ALARM, FlutterRingtonePlugin.ringtoneTypeFor("alarm"))
        assertEquals(RingtoneManager.TYPE_RINGTONE, FlutterRingtonePlugin.ringtoneTypeFor("ringtone"))
        assertEquals(RingtoneManager.TYPE_NOTIFICATION, FlutterRingtonePlugin.ringtoneTypeFor("notification"))
        assertNull(FlutterRingtonePlugin.ringtoneTypeFor(null))
        assertNull(FlutterRingtonePlugin.ringtoneTypeFor("all"))
    }

    @Test
    fun defaultSound_hasUriAndTitle() {
        assertEquals(
            mapOf("uri" to "content://media/internal/audio/media/7", "title" to "Cesium", "isDefault" to false),
            FlutterRingtonePlugin.defaultSound("content://media/internal/audio/media/7", "Cesium"),
        )
        assertEquals("Unknown", FlutterRingtonePlugin.defaultSound("content://x", null)["title"])
    }

    @Test
    fun getRingtones_withoutEngine_returnsEmptyList() {
        Mockito.verify(call("getRingtones", emptyMap())).success(emptyList<Map<String, Any>>())
    }
}
