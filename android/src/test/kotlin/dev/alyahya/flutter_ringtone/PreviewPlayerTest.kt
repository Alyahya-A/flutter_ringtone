package dev.alyahya.flutter_ringtone

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import org.mockito.ArgumentCaptor
import org.mockito.Mockito
import java.io.IOException
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals

/*
 * JVM unit tests for the MediaPlayer preview. MediaPlayer is a Mockito mock;
 * the handler and the executor run their work right away.
 */
internal class PreviewPlayerTest {

    private class FakeSystemSound : PreviewPlayer.SystemSound {
        var plays = 0
        var stops = 0
        override fun play() { plays++ }
        override fun stop() { stops++ }
    }

    private class FakeBackend : PreviewPlayer.Backend {
        val players = mutableListOf<MediaPlayer>()
        var sourceError: Exception? = null
        var system: FakeSystemSound? = FakeSystemSound()
        val sources = mutableListOf<PreviewPlayer.Request>()

        override fun newPlayer(): MediaPlayer =
            Mockito.mock(MediaPlayer::class.java).also { players.add(it) }

        override fun setSource(player: MediaPlayer, request: PreviewPlayer.Request) {
            sources.add(request)
            sourceError?.let { throw it }
        }

        override fun systemSound(request: PreviewPlayer.Request): PreviewPlayer.SystemSound? = system
    }

    private val backend = FakeBackend()
    private var replies = 0
    private val player = PreviewPlayer(immediateHandler(), Executor { it.run() }, backend)

    private fun immediateHandler(): Handler {
        val handler = Mockito.mock(Handler::class.java)
        Mockito.`when`(handler.post(Mockito.any())).thenAnswer {
            (it.arguments[0] as Runnable).run()
            true
        }
        return handler
    }

    private fun request(uri: String = "content://media/1", volume: Float = 1f) =
        PreviewPlayer.Request(uri, volume, AudioAttributes.USAGE_ALARM)

    private fun play(request: PreviewPlayer.Request = request()) = player.play(request) { replies++ }

    private fun preparedListener(mp: MediaPlayer): MediaPlayer.OnPreparedListener {
        val captor = ArgumentCaptor.forClass(MediaPlayer.OnPreparedListener::class.java)
        Mockito.verify(mp, Mockito.atLeastOnce()).setOnPreparedListener(captor.capture())
        return captor.allValues.first { it != null }
    }

    private fun errorListener(mp: MediaPlayer): MediaPlayer.OnErrorListener {
        val captor = ArgumentCaptor.forClass(MediaPlayer.OnErrorListener::class.java)
        Mockito.verify(mp, Mockito.atLeastOnce()).setOnErrorListener(captor.capture())
        return captor.allValues.first { it != null }
    }

    private fun completionListener(mp: MediaPlayer): MediaPlayer.OnCompletionListener {
        val captor = ArgumentCaptor.forClass(MediaPlayer.OnCompletionListener::class.java)
        Mockito.verify(mp, Mockito.atLeastOnce()).setOnCompletionListener(captor.capture())
        return captor.allValues.first { it != null }
    }

    @Test
    fun play_setsTheVolumeOnEveryAndroidVersion() {
        // Unit tests run with Build.VERSION.SDK_INT == 0, older than any
        // device: the volume must still reach MediaPlayer (issue #16).
        play(request(volume = 0.3f))
        val mp = backend.players.single()
        Mockito.verify(mp).setVolume(0.3f, 0.3f)
        Mockito.verify(mp).prepareAsync()
    }

    @Test
    fun play_repliesOnceTheSoundStarts() {
        play()
        val mp = backend.players.single()
        assertEquals(0, replies)
        preparedListener(mp).onPrepared(mp)
        Mockito.verify(mp).start()
        assertEquals(1, replies)
    }

    @Test
    fun play_fallsBackToTheSystemRingtoneWhenTheAppCannotOpenTheSound() {
        backend.sourceError = SecurityException("no access")
        play()
        Mockito.verify(backend.players.single()).release()
        assertEquals(1, backend.system!!.plays)
        assertEquals(1, replies)
    }

    @Test
    fun play_fallsBackToTheSystemRingtoneWhenPreparingFails() {
        play()
        val mp = backend.players.single()
        errorListener(mp).onError(mp, MediaPlayer.MEDIA_ERROR_UNKNOWN, 0)
        Mockito.verify(mp).release()
        assertEquals(1, backend.system!!.plays)
        assertEquals(1, replies)
    }

    @Test
    fun play_repliesWhenNothingCanPlayTheSound() {
        backend.sourceError = IOException("missing")
        backend.system = null
        play()
        assertEquals(1, replies)
    }

    @Test
    fun play_replacesThePreviewThatIsStillPreparing() {
        play(request("content://media/1"))
        play(request("content://media/2"))
        val (first, second) = backend.players
        Mockito.verify(first).release()
        assertEquals(1, replies)
        // A late callback from the replaced player changes nothing.
        preparedListener(first).onPrepared(first)
        Mockito.verify(first, Mockito.never()).start()
        preparedListener(second).onPrepared(second)
        Mockito.verify(second).start()
        assertEquals(2, replies)
    }

    @Test
    fun stop_releasesThePlayerAndRepliesToAPendingPlay() {
        play()
        player.stop()
        Mockito.verify(backend.players.single()).release()
        assertEquals(1, replies)
    }

    @Test
    fun stop_stopsTheSystemRingtone() {
        backend.sourceError = SecurityException("no access")
        play()
        player.stop()
        assertEquals(1, backend.system!!.stops)
    }

    @Test
    fun completion_releasesThePlayer() {
        play()
        val mp = backend.players.single()
        preparedListener(mp).onPrepared(mp)
        completionListener(mp).onCompletion(mp)
        Mockito.verify(mp).release()
        assertEquals(1, replies)
    }

    @Test
    fun errorWhilePlaying_releasesWithoutFallingBack() {
        play()
        val mp = backend.players.single()
        preparedListener(mp).onPrepared(mp)
        errorListener(mp).onError(mp, MediaPlayer.MEDIA_ERROR_SERVER_DIED, 0)
        Mockito.verify(mp).release()
        assertEquals(0, backend.system!!.plays)
    }

    @Test
    fun previewVolume_staysBetweenZeroAndOne() {
        assertEquals(1f, FlutterRingtonePlugin.previewVolume(null))
        assertEquals(1f, FlutterRingtonePlugin.previewVolume(Double.NaN))
        assertEquals(0f, FlutterRingtonePlugin.previewVolume(-2.0))
        assertEquals(1f, FlutterRingtonePlugin.previewVolume(3.0))
        assertEquals(0.5f, FlutterRingtonePlugin.previewVolume(0.5))
    }

    @Test
    fun usageFor_mapsEveryPreviewUsage() {
        assertEquals(AudioAttributes.USAGE_ALARM, FlutterRingtonePlugin.usageFor(null))
        assertEquals(AudioAttributes.USAGE_ALARM, FlutterRingtonePlugin.usageFor("alarm"))
        assertEquals(AudioAttributes.USAGE_NOTIFICATION_RINGTONE, FlutterRingtonePlugin.usageFor("ringtone"))
        assertEquals(AudioAttributes.USAGE_NOTIFICATION, FlutterRingtonePlugin.usageFor("notification"))
        assertEquals(AudioAttributes.USAGE_MEDIA, FlutterRingtonePlugin.usageFor("media"))
    }
}
