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
import kotlin.test.assertNull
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

        var mayVibrate = true
        val vibrations = mutableListOf<List<Long>>()
        var cancels = 0

        override fun canVibrate() = mayVibrate
        override fun vibrate(pattern: List<Long>, usage: Int) { vibrations.add(pattern) }
        override fun cancelVibration() { cancels++ }
    }

    private val backend = FakeBackend()
    private var replies = 0
    private val events = mutableListOf<Pair<String, String>>()
    private val positions = mutableListOf<Pair<Int, Int>>()
    private val delayed = mutableListOf<Runnable>()
    private var now = 0L
    private val player = PreviewPlayer(
        immediateHandler(),
        Executor { it.run() },
        backend,
        onEvent = { state, uri -> events.add(state to uri) },
        onPosition = { _, position, duration -> positions.add(position to duration) },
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

    private fun startedPlayer(uri: String = "content://media/1"): MediaPlayer =
        startedPlayerWith(request(uri))

    private fun startedPlayerWith(request: PreviewPlayer.Request): MediaPlayer {
        play(request)
        val mp = backend.players.last()
        preparedListener(mp).onPrepared(mp)
        return mp
    }

    private fun request(
        uri: String = "content://media/1",
        volume: Float = 1f,
        loop: Boolean = false,
        vibration: List<Long>? = null,
    ) = PreviewPlayer.Request(uri, volume, AudioAttributes.USAGE_ALARM, loop, vibration)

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
    fun pause_pausesAndReportsPaused() {
        val mp = startedPlayer()
        player.pause()
        Mockito.verify(mp).pause()
        assertEquals(listOf("started", "paused"), events.map { it.first })
        assertFalse(player.isPlaying)
        // Pausing again changes nothing.
        player.pause()
        assertEquals(2, events.size)
    }

    @Test
    fun resume_playsAgainAndReportsStarted() {
        val mp = startedPlayer()
        player.pause()
        player.resume()
        Mockito.verify(mp, Mockito.times(2)).start()
        assertEquals(listOf("started", "paused", "started"), events.map { it.first })
        assertTrue(player.isPlaying)
    }

    @Test
    fun resume_withoutPauseDoesNothing() {
        val mp = startedPlayer()
        player.resume()
        Mockito.verify(mp, Mockito.times(1)).start()
        assertEquals(1, events.size)
    }

    @Test
    fun stop_whilePausedReportsStopped() {
        startedPlayer()
        player.pause()
        player.stop()
        assertEquals(listOf("started", "paused", "stopped"), events.map { it.first })
    }

    @Test
    fun pauseAndSeek_doNothingWithoutAPreview() {
        player.pause()
        player.resume()
        player.seekTo(1000)
        assertTrue(events.isEmpty())
    }

    @Test
    fun pause_doesNothingForTheSystemRingtone() {
        backend.sourceError = SecurityException("no access")
        play()
        player.pause()
        assertEquals(listOf("started"), events.map { it.first })
        assertTrue(player.isPlaying)
    }

    @Test
    fun seekTo_movesThePlayingSound() {
        val mp = startedPlayer()
        player.seekTo(1500)
        Mockito.verify(mp).seekTo(1500)
        player.seekTo(-20)
        Mockito.verify(mp).seekTo(0)
    }

    @Test
    fun seekTo_whileOpeningAppliesBeforeTheStart() {
        play()
        val mp = backend.players.single()
        player.seekTo(800)
        Mockito.verify(mp, Mockito.never()).seekTo(Mockito.anyInt())
        preparedListener(mp).onPrepared(mp)
        val order = Mockito.inOrder(mp)
        order.verify(mp).seekTo(800)
        order.verify(mp).start()
    }

    @Test
    fun positions_areReportedWhilePlaying() {
        player.positionUpdates = true
        val mp = startedPlayer()
        Mockito.`when`(mp.duration).thenReturn(3000)
        Mockito.`when`(mp.currentPosition).thenReturn(200)
        runDelayed(PreviewPlayer.POSITION_INTERVAL_MS)
        Mockito.`when`(mp.currentPosition).thenReturn(400)
        runDelayed(PreviewPlayer.POSITION_INTERVAL_MS)
        assertEquals(listOf(200 to 3000, 400 to 3000), positions.takeLast(2))
    }

    @Test
    fun positions_stopWhilePausedAndAfterTheEnd() {
        player.positionUpdates = true
        val mp = startedPlayer()
        player.pause()
        // One update for the paused position, then the ticker stops.
        val afterPause = positions.size
        runDelayed(PreviewPlayer.POSITION_INTERVAL_MS)
        assertEquals(afterPause, positions.size)
        assertTrue(delayed.isEmpty())
        player.resume()
        player.stop()
        val afterStop = positions.size
        runDelayed(PreviewPlayer.POSITION_INTERVAL_MS)
        assertEquals(afterStop, positions.size)
        assertTrue(delayed.isEmpty())
        Mockito.verify(mp).pause()
    }

    @Test
    fun positions_needAListener() {
        startedPlayer()
        runDelayed(PreviewPlayer.POSITION_INTERVAL_MS)
        assertTrue(positions.isEmpty())
        assertTrue(delayed.isEmpty())
    }

    @Test
    fun positions_areReportedAfterASeek() {
        player.positionUpdates = true
        val mp = startedPlayer()
        Mockito.`when`(mp.currentPosition).thenReturn(1200)
        player.seekTo(1200)
        val captor = ArgumentCaptor.forClass(MediaPlayer.OnSeekCompleteListener::class.java)
        Mockito.verify(mp, Mockito.atLeastOnce()).setOnSeekCompleteListener(captor.capture())
        captor.allValues.first { it != null }.onSeekComplete(mp)
        assertEquals(1200, positions.last().first)
    }

    @Test
    fun previewPosition_andSeekArguments() {
        assertEquals(
            mapOf("uri" to "content://x", "position" to 5, "duration" to -1),
            FlutterRingtonePlugin.previewPosition("content://x", 5, -1),
        )
        assertEquals(0, FlutterRingtonePlugin.previewPositionMs(null))
        assertEquals(0, FlutterRingtonePlugin.previewPositionMs(-5))
        assertEquals(1500, FlutterRingtonePlugin.previewPositionMs(1500))
        assertEquals(Int.MAX_VALUE, FlutterRingtonePlugin.previewPositionMs(10_000_000_000L))
    }

    @Test
    fun vibration_startsWithTheSoundAndStopsWithIt() {
        val pattern = listOf(0L, 300L, 200L)
        play(request(vibration = pattern))
        assertTrue(backend.vibrations.isEmpty())
        val mp = backend.players.single()
        preparedListener(mp).onPrepared(mp)
        assertEquals(listOf(pattern), backend.vibrations)
        player.stop()
        assertEquals(1, backend.cancels)
    }

    @Test
    fun vibration_followsPauseAndResume() {
        play(request(vibration = FlutterRingtonePlugin.DEFAULT_VIBRATION))
        val mp = backend.players.single()
        preparedListener(mp).onPrepared(mp)
        player.pause()
        assertEquals(1, backend.cancels)
        player.resume()
        assertEquals(2, backend.vibrations.size)
        completionListener(mp).onCompletion(mp)
        assertEquals(2, backend.cancels)
    }

    @Test
    fun vibration_isLeftOutWithoutThePermission() {
        backend.mayVibrate = false
        startedPlayerWith(request(vibration = FlutterRingtonePlugin.DEFAULT_VIBRATION))
        assertTrue(backend.vibrations.isEmpty())
        assertEquals(listOf("started"), events.map { it.first })
        player.stop()
        assertEquals(0, backend.cancels)
    }

    @Test
    fun vibration_isOffByDefault() {
        startedPlayer()
        player.stop()
        assertTrue(backend.vibrations.isEmpty())
        assertEquals(0, backend.cancels)
    }

    @Test
    fun vibration_worksWithTheSystemRingtone() {
        backend.sourceError = SecurityException("no access")
        play(request(vibration = FlutterRingtonePlugin.DEFAULT_VIBRATION))
        assertEquals(1, backend.vibrations.size)
        player.stop()
        assertEquals(1, backend.cancels)
    }

    @Test
    fun previewVibration_readsTheDartArguments() {
        assertNull(FlutterRingtonePlugin.previewVibration(false, listOf(0, 100)))
        assertEquals(FlutterRingtonePlugin.DEFAULT_VIBRATION, FlutterRingtonePlugin.previewVibration(true, null))
        assertEquals(FlutterRingtonePlugin.DEFAULT_VIBRATION, FlutterRingtonePlugin.previewVibration(true, emptyList()))
        assertEquals(listOf(0L, 100L, 50L), FlutterRingtonePlugin.previewVibration(true, listOf(-5, 100, 50L)))
        // A pattern that never vibrates is no vibration.
        assertNull(FlutterRingtonePlugin.previewVibration(true, listOf(500, 0, 500)))
        assertNull(FlutterRingtonePlugin.previewVibration(true, listOf(500)))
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
