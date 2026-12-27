package nl.nasi.app.data.media

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import nl.nasi.app.data.nas.BlockReader
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasFile
import nl.nasi.app.data.nas.NasPath
import java.io.IOException

/** Laat Media3 rechtstreeks `nasi://`-adressen afspelen. */
@OptIn(UnstableApi::class)
class NasDataSource(private val client: () -> NasClient?) : BaseDataSource(true) {
    private var file: NasFile? = null
    private var reader: BlockReader? = null
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L
    private var started = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        val opened = openFile(dataSpec.uri)
        file = opened
        if (dataSpec.position > opened.size) {
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        }
        reader = BlockReader(opened)
        position = dataSpec.position
        val available = opened.size - position
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) available else minOf(dataSpec.length, available)
        started = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val wanted = minOf(length.toLong(), remaining).toInt()
        val read = checkNotNull(reader).read(position, buffer, offset, wanted)
        if (read <= 0) throw IOException("Het bestand is korter dan verwacht.")
        position += read
        remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        reader = null
        try {
            file?.close()
        } finally {
            file = null
            if (started) {
                started = false
                transferEnded()
            }
        }
    }

    private fun openFile(uri: Uri): NasFile {
        try {
            val nas = client() ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")
            return nas.openRead(NasPath.parse(uri.toString()))
        } catch (error: NasException) {
            if (error.reason != NasException.Reason.NOT_FOUND) throw error
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)
        } catch (error: IllegalArgumentException) {
            throw IOException(error.message, error)
        }
    }
}

@OptIn(UnstableApi::class)
class NasDataSourceFactory(private val client: () -> NasClient?) : DataSource.Factory {
    override fun createDataSource(): DataSource = NasDataSource(client)
}
