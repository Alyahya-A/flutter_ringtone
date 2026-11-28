package dev.alyahya.flutter_ringtone

import kotlin.test.Test
import kotlin.test.assertEquals

internal class PreviewSourceTest {

    @Test
    fun assetUris_giveTheFlutterAssetKey() {
        assertEquals(PreviewSource.Asset("assets/beep.wav"), PreviewSource.of("asset:///assets/beep.wav"))
        assertEquals(PreviewSource.Asset("assets/beep.wav"), PreviewSource.of("asset://assets/beep.wav"))
        assertEquals(
            PreviewSource.Asset("packages/sounds/assets/a.mp3"),
            PreviewSource.of("asset:///packages/sounds/assets/a.mp3"),
        )
    }

    @Test
    fun anEmptyAssetKeyIsNotAnAsset() {
        assertEquals(PreviewSource.Other, PreviewSource.of("asset:///"))
    }

    @Test
    fun filesAreAbsolutePathsOrFileUris() {
        assertEquals(
            PreviewSource.File("/data/user/0/app/files/ringtones/alarm.ogg"),
            PreviewSource.of("/data/user/0/app/files/ringtones/alarm.ogg"),
        )
        assertEquals(PreviewSource.File("/sdcard/a b.mp3"), PreviewSource.of("file:///sdcard/a%20b.mp3"))
        assertEquals(PreviewSource.File("/sdcard/a.mp3"), PreviewSource.of("file:///sdcard/a.mp3"))
    }

    @Test
    fun otherUrisAreOpenedAsUris() {
        assertEquals(PreviewSource.Other, PreviewSource.of("content://media/internal/audio/media/12"))
        assertEquals(PreviewSource.Other, PreviewSource.of("content://settings/system/alarm_alert"))
        assertEquals(PreviewSource.Other, PreviewSource.of("android.resource://app/raw/beep"))
        assertEquals(PreviewSource.Other, PreviewSource.of("relative/path.mp3"))
    }

    @Test
    fun assetCopyNamesAreSafe() {
        assertEquals(
            "flutter_assets_assets_my_sound_1_.wav",
            "flutter_assets/assets/my sound(1).wav".replace(FlutterRingtonePlugin.UNSAFE_FILE_CHARS, "_"),
        )
    }
}
