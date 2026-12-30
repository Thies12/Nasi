package nl.nasi.app.cast

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.rack.SKEW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastDecisionsTest {
    private val song = NasEntry(NasPath("muziek", "a/b.mp3"), false, 1, 1)
    private val base = CastState(available = true, targets = listOf(CastTarget("1", "Tv")))

    @Test
    fun `alles wat klaarstaat gaat mee op dezelfde plek`() {
        assertEquals(5_000L, moveOverAt(true, 5_000, 200_000))
        assertEquals(0L, moveOverAt(true, 0, 0))
        assertEquals(0L, moveOverAt(true, 199_500, 200_000))
        assertNull(moveOverAt(false, 5_000, 200_000))
    }

    @Test
    fun `een keer opnieuw sturen en dan melden`() {
        assertEquals(LoadStep.DONE, afterLoad(true, 1))
        assertEquals(LoadStep.RETRY, afterLoad(false, 1))
        assertEquals(LoadStep.GIVE_UP, afterLoad(false, 2))
    }

    @Test
    fun `alleen onze eigen adressen of laden tellen`() {
        assertTrue(loadSeen(listOf("x"), setOf("x"), false))
        assertTrue(loadSeen(emptyList(), setOf("x"), true))
        assertFalse(loadSeen(listOf("oud"), setOf("x"), false))
    }

    @Test
    fun `verbinden begint en slaagt`() {
        val busy = base.copy(message = "oud").startingWith("Tv")
        assertEquals("Tv", busy.connecting)
        assertNull(busy.message)
        val done = busy.connectedTo("Tv", 0.5f)
        assertTrue(done.connected)
        assertNull(done.connecting)
        assertEquals(base.targets, done.targets)
    }

    @Test
    fun `mislukken wist wat klaarstond`() {
        val held = base.startingWith("Tv").copy(kind = FileKind.AUDIO, queue = listOf(song))
        val failed = held.connectFailed("mis")
        assertNull(failed.connecting)
        assertNull(failed.kind)
        assertEquals("mis", failed.message)
        val connected = base.connectedTo("Tv", 1f)
        assertEquals(connected, connected.connectFailed("mis"))
    }

    @Test
    fun `het einde van een oude sessie stoort een nieuwe poging niet`() {
        val again = base.connectedTo("Tv", 1f).startingWith("Tv")
        assertEquals("Tv", again.ended().connecting)
        assertFalse(again.ended().connected)
        assertFalse(base.connectedTo("Tv", 1f).ended().connected)
    }



    @Test
    fun `het doosje met schijf past in het plaatje`() {
        val at = tvArtGeometry(1080)
        assertTrue(at.left - at.spine > 0)
        assertTrue(at.left + at.discCenterX + at.discRadius < 1080)
        assertTrue(at.top - at.spine * (0.5f + SKEW) > 0)
        assertTrue(at.top + at.width * (1 + SKEW * 1.2f) < 1080)
        // Ongeveer in het midden.
        assertEquals(at.left - at.spine, 1080 - (at.left + at.discCenterX + at.discRadius), 1f)
    }

    @Test
    fun `een leesfout geeft niets terug`() = runBlocking {
        assertNull(orNullOnError<String> { throw java.io.IOException("weg") })
    }

    @Test
    fun `iets anders kiezen is geen leesfout`() = runBlocking {
        var reported = false
        val loading = launch {
            orNullOnError<String> { awaitCancellation() }
            reported = true
        }
        yield()
        loading.cancel()
        loading.join()
        assertFalse(reported)
    }
}
