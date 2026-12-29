package nl.nasi.app.data.nas

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BlockReaderTest {
    private val data = ByteArray(1000) { it.toByte() }
    private var calls = 0

    // Geeft met opzet hooguit 60 bytes per keer, zoals een server dat mag doen.
    private val reader = BlockReader(data.size.toLong(), { position, buffer, offset, length ->
        calls++
        val count = minOf(length, 60, data.size - position.toInt())
        data.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
        count
    }, blockSize = 200)

    @Test fun servesSmallReadsFromOneBlock() {
        val buffer = ByteArray(10)
        for (position in 0 until 200 step 10) assertEquals(10, reader.read(position.toLong(), buffer, 0, 10))
        assertEquals(4, calls)
        assertArrayEquals(data.copyOfRange(190, 200), buffer)
    }

    @Test fun seeksAndStopsAtTheEnd() {
        val buffer = ByteArray(100)
        assertEquals(10, reader.read(990, buffer, 0, 100))
        assertArrayEquals(data.copyOfRange(990, 1000), buffer.copyOf(10))
        assertEquals(-1, reader.read(1000, buffer, 0, 1))
        assertEquals(0, reader.read(0, buffer, 0, 0))
        assertEquals(1, reader.read(5, buffer, 3, 1))
        assertEquals(data[5], buffer[3])
    }
}
