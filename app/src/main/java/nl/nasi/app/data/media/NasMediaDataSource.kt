package nl.nasi.app.data.media

import android.media.MediaDataSource
import nl.nasi.app.data.nas.BlockReader
import nl.nasi.app.data.nas.NasFile

/** Laat MediaMetadataRetriever in een bestand op de NAS lezen. Sluiten sluit ook het bestand. */
internal class NasMediaDataSource(private val file: NasFile) : MediaDataSource() {
    private val reader = BlockReader(file, 256 * 1024)

    /** De eerste leesfout; MediaMetadataRetriever slikt die zelf in en doet dan of er niets is. */
    @Volatile
    var failure: Throwable? = null
        private set

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int = try {
        reader.read(position, buffer, offset, size)
    } catch (error: Throwable) {
        if (failure == null) failure = error
        throw error
    }

    override fun getSize(): Long = file.size

    override fun close() = file.close()
}
