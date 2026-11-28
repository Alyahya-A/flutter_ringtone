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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/*
 * JVM unit tests for the MediaPlayer preview. MediaPlayer is a Mockito mock;
 * the handler and the executor run their work right away.
 */
internal class PreviewPlayerTest {

    private class FakeSystemSound : PreviewPlayer.SystemSound {
        var plays = 0
        var stops = 0
        override var isPlaying = false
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
    private val events = mutableListOf<Pair<String, String>>()
    private val delayed = mutableListOf<Runnable>()
    private var now = 0L
    private val player = PreviewPlayer(
        immediateHandler(),
        Executor { it.run() },
        backend,
        onEvent = { state, uri -> events.add(state to uri) },
        clock = { now },
    )

    // post runs right away; postDelayed waits for runDelayed().
    private fun immediateHandler(): Handler {
        val handler = Mockito.mock(Handler::class.java)
        Mockito.`when`(handler.post(Mockito.any())).thenAnswer {
            (it.arguments[0] as Runnable).run()
            true
        }
        Mockito.`when`(handler.postDelayed(Mockito.any(), Mockito.anyLong())).thenAnswer {
            delayed.add(it.arguments[0] as Runnable)
            true
        }
        return handler
    }

    private fun runDelayed(advanceMs: Long) {
        now += advanceMs
        val due = delayed.toList()
        delayed.clear()
        due.forEach { it.run() }
    }

    private fun startedPlayer(uri: String = "content://media/1"): MediaPlayer {
        play(request(uri))
        val mp = backend.players.last()
        preparedListener(mp).onPrepared(mp)
        return mp
    }

    private fun request(uri: String = "content://media/1", volume: Float = 1f, loop: Boolean = false) =
        PreviewPlayer.Request(uri, volume, AudioAttributes.USAGE_ALARM, loop)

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
    fun events_reportStartAndCompletion() {
        val mp = startedPlayer()
        assertEquals(listOf("started" to "content://media/1"), events)
        assertTrue(player.isPlaying)
        completionListener(mp).onCompletion(mp)
        assertEquals("completed" to "content://media/1", events.last())
        assertFalse(player.isPlaying)
    }

    @Test
    fun events_reportStop() {
        startedPlayer()
        player.stop()
        assertEquals(listOf("started", "stopped"), events.map { it.first })
        assertFalse(player.isPlaying)
        // Stopping again sends nothing.
        player.stop()
        assertEquals(2, events.size)
    }

    @Test
    fun events_aReplacedPreviewStopsBeforeTheNextStarts() {
        startedPlayer("content://media/1")
        startedPlayer("content://media/2")
        assertEquals(
            listOf(
                "started" to "content://media/1",
                "stopped" to "content://media/1",
                "started" to "content://media/2",
            ),
            events,
        )
    }

    @Test
    fun events_nothingIsReportedForAPreviewStoppedBeforeItStarted() {
        play()
        assertFalse(player.isPlaying)
        player.stop()
        assertTrue(events.isEmpty())
    }

    @Test
    fun events_anErrorWhilePlayingReportsStopped() {
        val mp = startedPlayer()
        errorListener(mp).onError(mp, MediaPlayer.MEDIA_ERROR_SERVER_DIED, 0)
        assertEquals("stopped", events.last().first)
    }

    @Test
    fun systemSound_reportsCompletionOnceItStopsPlaying() {
        backend.sourceError = SecurityException("no access")
        play()
        val sound = backend.system!!
        assertEquals(listOf("started"), events.map { it.first })
        assertTrue(player.isPlaying)
        sound.isPlaying = true
        runDelayed(PreviewPlayer.SYSTEM_SOUND_POLL_MS)
        assertEquals(1, events.size)
        sound.isPlaying = false
        runDelayed(PreviewPlayer.SYSTEM_SOUND_POLL_MS)
        assertEquals("completed", events.last().first)
        assertFalse(player.isPlaying)
        assertTrue(delayed.isEmpty())
    }

    @Test
    fun systemSound_waitsBeforeTrustingANotPlayingStart() {
        // The system's remote player can report "not playing" right after play().
        backend.sourceError = SecurityException("no access")
        play()
        runDelayed(PreviewPlayer.SYSTEM_SOUND_POLL_MS)
        assertTrue(player.isPlaying)
        runDelayed(PreviewPlayer.SYSTEM_SOUND_GRACE_MS)
        assertEquals("completed", events.last().first)
    }

    @Test
    fun loop_isSetOnTheMediaPlayerBeforePreparing() {
        play(request(loop = true))
        val mp = backend.players.single()
        val order = Mockito.inOrder(mp)
        order.verify(mp).isLooping = true
        order.verify(mp).prepareAsync()
    }

    @Test
    fun loop_isOffByDefault() {
        play()
        Mockito.verify(backend.players.single()).isLooping = false
    }

    @Test
    fun loop_restartsTheSystemSoundInsteadOfCompleting() {
        backend.sourceError = SecurityException("no access")
        play(request(loop = true))
        val sound = backend.system!!
        sound.isPlaying = true
        runDelayed(PreviewPlayer.SYSTEM_SOUND_POLL_MS)
        sound.isPlaying = false
        runDelayed(PreviewPlayer.SYSTEM_SOUND_POLL_MS)
        assertEquals(2, sound.plays)
        assertEquals(listOf("started"), events.map { it.first })
        assertTrue(player.isPlaying)
        // It keeps being watched until stopPreview.
        assertEquals(1, delayed.size)
        player.stop()
        assertEquals(listOf("started", "stopped"), events.map { it.first })
    }

    @Test
    fun previewEvent_carriesStateAndUri() {
        assertEquals(
            mapOf("state" to "started", "uri" to "content://x"),
            FlutterRingtonePlugin.previewEvent("started", "content://x"),
        )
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
