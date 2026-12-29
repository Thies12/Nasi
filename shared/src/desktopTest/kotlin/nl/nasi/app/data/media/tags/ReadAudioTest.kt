package nl.nasi.app.data.media.tags

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.random.Random

class ReadAudioTest {
    private fun source(bytes: ByteArray) = TagSource(bytes.size.toLong()) { at, length ->
        bytes.copyOfRange(at.toInt(), at.toInt() + length)
    }

    private fun bytes(build: ByteArrayOutputStream.() -> Unit) = ByteArrayOutputStream().apply(build).toByteArray()

    private fun ByteArrayOutputStream.text(value: String) = write(value.toByteArray(Charsets.ISO_8859_1))
    private fun ByteArrayOutputStream.be32(value: Int) = write(byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte()))
    private fun ByteArrayOutputStream.le32(value: Int) = write(byteArrayOf(value.toByte(), (value shr 8).toByte(), (value shr 16).toByte(), (value shr 24).toByte()))

    private val picture = byteArrayOf(-1, -40, -1, 1, 2, 3)

    private fun frame(id: String, body: ByteArray) = bytes {
        text(id); be32(body.size); write(0); write(0); write(body)
    }

    private fun mp3(): ByteArray {
        val frames = bytes {
            write(frame("TIT2", byteArrayOf(3) + "Caf\u00e9".toByteArray()))
            write(frame("TPE1", byteArrayOf(1) + "Zo\u00eb".toByteArray(Charsets.UTF_16)))
            write(frame("TRCK", byteArrayOf(0) + "3/12".toByteArray()))
            write(frame("TYER", byteArrayOf(0) + "2024".toByteArray()))
            write(frame("APIC", bytes { write(0); text("image/jpeg"); write(0); write(3); write(0); write(picture) }))
        }
        // Lengte is kleiner dan 128, dus gewoon en "syncsafe" schrijven is hier niet hetzelfde: per 7 bits.
        val size = frames.size
        return bytes {
            text("ID3"); write(3); write(0); write(0)
            listOf(21, 14, 7, 0).forEach { write(size shr it and 0x7F) }
            write(frames)
            // MPEG-1 laag III, 128 kbit/s, 44,1 kHz, en dan niets dan nullen.
            write(byteArrayOf(-1, -5, -112, 0))
            write(ByteArray(16_000 - 4))
        }
    }

    @Test
    fun readsId3WithCoverAndLength() {
        val info = readAudio(source(mp3()))
        assertEquals("Caf\u00e9", info.tags.title)
        assertEquals("Zo\u00eb", info.tags.artist)
        assertEquals(3, info.tags.track)
        assertEquals(2024, info.tags.year)
        assertEquals(1000L, info.tags.durationMs)
        assertArrayEquals(picture, info.cover)
    }

    @Test
    fun readsFlac() {
        val comments = bytes {
            le32(0); le32(2)
            listOf("TITLE=Kade", "ARTIST=Het Orkest").forEach { le32(it.length); text(it) }
        }
        val info = bytes {
            text("fLaC")
            write(0); write(0); write(0); write(34)
            val stream = ByteArray(34)
            // 44100 Hz, 2 kanalen, 16 bits, 88200 samples.
            byteArrayOf(0x0A, -60, 0x42, -16, 0, 1, 0x58, -120).copyInto(stream, 10)
            write(stream)
            write(0x84); write(0); write(0); write(comments.size); write(comments)
        }.let { readAudio(source(it)).tags }
        assertEquals("Kade", info.title)
        assertEquals("Het Orkest", info.artist)
        assertEquals(2000L, info.durationMs)
    }

    private fun atom(type: String, body: ByteArray) = bytes { be32(body.size + 8); text(type); write(body) }

    @Test
    fun readsMp4WithTheMovieBlockAtTheEnd() {
        val header = bytes { be32(0); be32(0); be32(0); be32(1000); be32(5000); write(ByteArray(80)) }
        fun item(type: String, value: ByteArray) = atom(type, atom("data", bytes { be32(1); be32(0); write(value) }))
        val list = item("\u00A9nam", "Duin".toByteArray()) + item("trkn", byteArrayOf(0, 0, 0, 7, 0, 9, 0, 0)) +
            item("covr", picture)
        val meta = atom("meta", bytes { be32(0); write(atom("ilst", list)) })
        val file = atom("ftyp", "M4A ".toByteArray()) + atom("mdat", ByteArray(500)) +
            atom("moov", atom("mvhd", header) + atom("udta", meta))
        val info = readAudio(source(file))
        assertEquals("Duin", info.tags.title)
        assertEquals(7, info.tags.track)
        assertEquals(5000L, info.tags.durationMs)
        assertArrayEquals(picture, info.cover)
    }

    /** Kapotte en onzinnige bestanden geven nooit een crash. */
    @Test
    fun brokenFilesAreHarmless() {
        val random = Random(7)
        val starts = listOf("ID3\u0003\u0000\u0000", "ID3\u0004\u0000@", "fLaC", "OggS", "\u0000\u0000\u0000\u0018ftyp", "")
        repeat(3_000) { round ->
            val noise = random.nextBytes(random.nextInt(0, 400))
            val start = starts[round % starts.size].toByteArray(Charsets.ISO_8859_1)
            readAudio(source(start + noise))
        }
        val whole = mp3()
        for (length in 0 until 200) readAudio(source(whole.copyOf(length)))
        assertNull(readAudio(source(ByteArray(0))).tags.title)
    }

    /** Een lengte van gigabytes in het bestand mag niet tot zo'n groot blok in het geheugen leiden. */
    @Test
    fun hugeLengthsAreNotAllocated() {
        var largest = 0
        val bytes = "fLaC".toByteArray() + byteArrayOf(4, -1, -1, -1) + "ID3".toByteArray()
        readAudio(TagSource(Long.MAX_VALUE / 2) { at, length ->
            largest = maxOf(largest, length)
            ByteArray(length).also { out -> if (at < bytes.size) bytes.copyInto(out, 0, at.toInt(), minOf(bytes.size, at.toInt() + length)) }
        })
        assert(largest <= 17 * 1024 * 1024) { "gelezen: $largest" }
    }
}
