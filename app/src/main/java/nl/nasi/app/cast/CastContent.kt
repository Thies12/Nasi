package nl.nasi.app.cast

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasPath
import java.io.Closeable

/** Iets dat de tv mag ophalen. */
interface CastContent {
    val mimeType: String
    fun open(): CastReader
}

interface CastReader : Closeable {
    val size: Long

    /** Als InputStream.read, maar vanaf een vaste plek. */
    fun read(position: Long, buffer: ByteArray, length: Int): Int
}

/** Een bestand dat tijdens het versturen van de NAS gelezen wordt. */
class NasContent(
    private val client: NasClient,
    private val path: NasPath,
    override val mimeType: String,
) : CastContent {
    override fun open(): CastReader {
        val file = client.openRead(path)
        return object : CastReader {
            override val size = file.size
            override fun read(position: Long, buffer: ByteArray, length: Int) = file.read(position, buffer, 0, length)
            override fun close() = file.close()
        }
    }
}

/** Wordt bij elke vraag opnieuw gemaakt en niet bewaard; mislukt het, dan krijgt de tv "niet gevonden". */
class FreshContent(override val mimeType: String, private val produce: () -> ByteArray) : CastContent {
    override fun open(): CastReader = BytesContent(mimeType, produce).open()
}

/** Iets kleins (een verkleinde foto of hoes), pas gemaakt als de tv erom vraagt. */
class BytesContent(override val mimeType: String, produce: () -> ByteArray) : CastContent {
    private val bytes by lazy(produce)

    override fun open(): CastReader {
        val data = bytes
        return object : CastReader {
            override val size = data.size.toLong()
            override fun read(position: Long, buffer: ByteArray, length: Int): Int {
                if (position >= data.size) return -1
                val count = minOf(length, data.size - position.toInt())
                data.copyInto(buffer, 0, position.toInt(), position.toInt() + count)
                return count
            }
            override fun close() = Unit
        }
    }
}
