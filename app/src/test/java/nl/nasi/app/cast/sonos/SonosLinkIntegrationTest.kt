package nl.nasi.app.cast.sonos

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import nl.nasi.app.cast.PairingState
import nl.nasi.app.cast.TvEvents
import nl.nasi.app.cast.TvLink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

/** [SonosLink] tegen een nepspeaker op deze computer. */
class SonosLinkIntegrationTest {
    private val speaker = FakeSpeaker()

    /** Staat in voor de main thread. */
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(main + SupervisorJob())
    private val events = Events()
    private val link = SonosLink(
        scope, events,
        find = { SonosSpeaker("A", "Keuken", "127.0.0.1", speaker.port) },
        http = SonosHttp(allowed = { it.isLoopbackAddress }),
        pollMs = 30,
    )
    private val tracks = (1..3).map { SonosTrack("http://127.0.0.1:1/t$it.mp3", "audio/mpeg", "Nummer $it") }

    @After fun close() {
        scope.cancel()
        main.close()
        speaker.close()
    }

    private class Events : TvEvents {
        @Volatile var connected = false
        @Volatile var ended = false
        @Volatile var index = -1
        @Volatile var playing = false
        @Volatile var message: String? = null
        val messages = mutableListOf<String>()

        override fun connecting(from: TvLink, name: String) = Unit
        override fun connected(from: TvLink, name: String, volume: Float): Boolean {
            connected = true
            return true
        }
        override fun connectFailed(from: TvLink, reason: String?) {
            message = reason
        }
        override fun ending(from: TvLink) = Unit
        override fun ended(from: TvLink) {
            ended = true
        }
        override fun played(from: TvLink, index: Int, count: Int, title: String?, artist: String?, isPlaying: Boolean) {
            this.index = index
            playing = isPlaying
        }
        override fun volume(from: TvLink, volume: Float) = Unit
        override fun arrived(from: TvLink, ids: List<String>, busy: Boolean) = Unit
        override fun cannotPlay(from: TvLink) = Unit
        override fun message(from: TvLink, text: String?) {
            message = text
            text?.let { messages += it }
        }
        override fun pairing(from: TvLink, state: PairingState?) = Unit
    }

    private fun until(what: String, check: () -> Boolean) {
        repeat(300) {
            if (check()) return
            Thread.sleep(10)
        }
        throw AssertionError("Niet gebeurd: $what; ${speaker.actions}")
    }

    private fun onMain(block: () -> Unit) = runBlocking { withContext(main) { block() } }

    private fun startQueue(from: Long = 0) {
        onMain { link.connect("sonos:A") }
        until("verbonden") { events.connected }
        onMain { link.send(tracks, 0, from) }
        until("speelt") { speaker.state == "PLAYING" && speaker.next == tracks[1].url }
    }

    @Test fun playsSeeksAndMovesThroughTheQueue() {
        startQueue(from = 20_000)
        assertEquals(tracks[0].url, speaker.uri)
        assertEquals(20, speaker.seconds)
        // Het volume wordt nooit uit zichzelf gezet, en de eigen wachtrij van de speaker niet aangeraakt.
        assertTrue(speaker.actions.none { "Volume" in it || "Queue" in it })

        // De speaker gaat zelf naar het volgende.
        onMain {
            speaker.uri = speaker.next
            speaker.seconds = 1
        }
        until("volgende klaargezet") { events.index == 1 && speaker.next == tracks[2].url }

        onMain { link.togglePlay() }
        until("pauze") { speaker.state == "PAUSED_PLAYBACK" && !events.playing }
        onMain { link.next() }
        until("derde") { speaker.uri == tracks[2].url && speaker.state == "PLAYING" }

        // Aan het einde van de wachtrij blijft het stil.
        speaker.seconds = 59
        Thread.sleep(150)
        speaker.state = "STOPPED"
        until("klaar") { !events.playing && link.position == 0L }

        onMain { link.setVolume(0.35f) }
        until("volume") { speaker.volume == 35 }
    }

    @Test fun startsTheNextOneItselfWithoutGapless() {
        startQueue()
        speaker.seconds = 58
        Thread.sleep(150)
        speaker.state = "STOPPED"
        until("tweede") { speaker.uri == tracks[1].url && speaker.state == "PLAYING" && events.index == 1 }
    }

    @Test fun knowsTheLengthWhenTheSpeakerDoesNot() {
        speaker.length = "0:00:00"
        onMain { link.connect("sonos:A") }
        until("verbonden") { events.connected }
        // Het eerste nummer heeft zijn duur al, die van de andere wordt pas gelezen als het nodig is.
        val queue = listOf(tracks[0].copy(durationMs = 60_000), tracks[1], tracks[2])
        onMain { link.send(queue, 0, 0) { if (it.url == tracks[1].url) 90_000 else 0 } }
        until("speelt") { speaker.state == "PLAYING" && speaker.next == tracks[1].url }
        assertTrue("duration=\"0:01:00\"" in speaker.metadata)
        assertEquals(60_000L, link.duration)
        onMain { link.seekTo(30_000) }
        until("gespoeld") { speaker.seconds == 30 && link.position >= 30_000 }

        // Ook het einde wordt nu herkend.
        speaker.seconds = 58
        Thread.sleep(150)
        speaker.state = "STOPPED"
        until("tweede") { speaker.uri == tracks[1].url && events.index == 1 && link.duration == 90_000L }
        assertTrue("duration=\"0:01:30\"" in speaker.metadata)
    }

    @Test fun skipsWhatTheSpeakerRefuses() {
        speaker.refuses = { it == tracks[0].url }
        onMain { link.connect("sonos:A") }
        until("verbonden") { events.connected }
        onMain { link.send(tracks, 0, 0) }
        until("tweede") { speaker.uri == tracks[1].url && speaker.state == "PLAYING" }
        assertTrue(SONOS_SKIPPED in events.messages)
    }

    @Test fun stopsSteeringWhenAnotherAppTakesOver() {
        startQueue()
        speaker.uri = "x-sonos-spotify:iets"
        until("losgelaten") { events.ended }
        assertEquals(SONOS_TAKEN, events.message)
        val sent = speaker.actions.size
        onMain {
            link.next()
            link.togglePlay()
            link.disconnect()
        }
        Thread.sleep(200)
        assertEquals(sent, speaker.actions.size)
        assertEquals("PLAYING", speaker.state)
    }

    @Test fun disconnectingStopsOurOwnMusic() {
        startQueue()
        onMain { link.disconnect() }
        until("gestopt") { speaker.state == "STOPPED" }
    }

    @Test fun aSilentSpeakerEndsTheSession() {
        startQueue()
        speaker.close()
        until("opgegeven") { events.ended }
        assertEquals(SONOS_QUIET, events.message)
    }
}
