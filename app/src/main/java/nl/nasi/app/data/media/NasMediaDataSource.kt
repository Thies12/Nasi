package nl.nasi.app.data.media

import android.media.MediaDataSource
import nl.nasi.app.data.nas.BlockReader
import nl.nasi.app.data.nas.NasFile

/** Laat MediaMetadataRetriever in een bestand op de NAS lezen. Sluiten sluit ook het bestand. */
internal class NasMediaDataSource(private val file: NasFile) : MediaDataSource() {
    private val reader = BlockReader(file, 256 * 1024)

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int =
        reader.read(position, buffer, offset, size)

    override fun getSize(): Long = file.size

    override fun close() = file.close()
}
