package nl.nasi.app.ui

import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.music.endLabel
import nl.nasi.app.ui.music.knownDuration
import nl.nasi.app.ui.music.progressOf
import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {
    private val song = NasEntry(NasPath("map").child("a.mp3"), false, 10, 1)
    private val tags = mapOf(song.path.toUriString() to TrackTags(modified = 1, size = 10, durationMs = 200_000))

    @Test
    fun `onbekende duur geeft een lege balk en geen eindtijd`() {
        assertEquals(0L, knownDuration(0, song, emptyMap()))
        assertEquals(0f, progressOf(5_000, 0))
        assertEquals("-:--", endLabel(0))
    }

    @Test
    fun `anders de duur uit het bestand, tot de speler hem weet`() {
        assertEquals(200_000L, knownDuration(0, song, tags))
        assertEquals(180_000L, knownDuration(180_000, song, tags))
        // Gegevens van een oudere versie van het bestand tellen niet.
        assertEquals(0L, knownDuration(0, song.copy(size = 11), tags))
        assertEquals("3:20", endLabel(200_000))
    }
}
