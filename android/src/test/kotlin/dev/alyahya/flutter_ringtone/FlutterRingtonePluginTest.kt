package dev.alyahya.flutter_ringtone

import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import org.mockito.Mockito
import kotlin.test.Test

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
