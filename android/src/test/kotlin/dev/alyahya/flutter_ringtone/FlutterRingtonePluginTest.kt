package dev.alyahya.flutter_ringtone

import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.mockito.Mockito
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/*
 * JVM unit tests for the paths that need no Android runtime: with no activity
 * attached, every call must still complete instead of hanging the Dart future.
 *
 * Run from example/android: ./gradlew :flutter_ringtone:testDebugUnitTest
 */
internal class FlutterRingtonePluginTest {

    private fun call(method: String, args: Map<String, Any?>? = null): MethodChannel.Result {
        val result = Mockito.mock(MethodChannel.Result::class.java)
        FlutterRingtonePlugin().onMethodCall(MethodCall(method, args), result)
        return result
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
    fun copyRingtoneToStorage_withoutActivity_returnsNull() {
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
    fun playPreview_withoutActivity_completes() {
        Mockito.verify(call("playPreview", mapOf("uri" to "content://x"))).success(null)
    }

    @Test
    fun stopPreview_completes() {
        Mockito.verify(call("stopPreview")).success(null)
    }

    @Test
    fun getRingtones_withoutActivity_returnsEmptyList() {
        Mockito.verify(call("getRingtones", emptyMap())).success(emptyList<Map<String, Any>>())
    }
}
