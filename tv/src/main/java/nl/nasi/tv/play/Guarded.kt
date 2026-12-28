package nl.nasi.tv.play

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MS = 15_000

/**
 * Haalt een adres op, maar alleen als [allowed] het goedvindt. Doorverwijzingen worden nooit gevolgd, zodat
 * de tv niet ergens anders heen gestuurd kan worden.
 */
internal fun openGuarded(url: String, from: Long, allowed: (String) -> Boolean): HttpURLConnection {
    if (!allowed(url)) throw IOException("Adres niet toegestaan")
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.instanceFollowRedirects = false
    connection.connectTimeout = TIMEOUT_MS
    connection.readTimeout = TIMEOUT_MS
    if (from > 0) connection.setRequestProperty("Range", "bytes=$from-")
    val code = connection.responseCode
    val expected = if (from > 0) HttpURLConnection.HTTP_PARTIAL else HttpURLConnection.HTTP_OK
    if (code != expected) {
        connection.disconnect()
        throw IOException("Antwoord $code")
    }
    return connection
}

/** De bron voor de speler. */
@OptIn(UnstableApi::class)
internal class GuardedSource(private val allowed: (String) -> Boolean) : BaseDataSource(true) {
    private var connection: HttpURLConnection? = null
    private var stream: InputStream? = null
    private var uri: Uri? = null
    private var left = C.LENGTH_UNSET.toLong()

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val opened = try {
            openGuarded(dataSpec.uri.toString(), dataSpec.position, allowed)
        } catch (error: IOException) {
            throw DataSourceException(error, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        }
        connection = opened
        stream = opened.inputStream
        val size = opened.contentLengthLong
        left = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else size
        transferStarted(dataSpec)
        return left
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (left == 0L) return C.RESULT_END_OF_INPUT
        val wanted = if (left < 0) length else minOf(length.toLong(), left).toInt()
        val count = stream?.read(buffer, offset, wanted) ?: -1
        if (count < 0) {
            if (left > 0) throw DataSourceException(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
            return C.RESULT_END_OF_INPUT
        }
        if (left > 0) left -= count
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val opened = connection != null
        runCatching { stream?.close() }
        connection?.disconnect()
        stream = null
        connection = null
        uri = null
        if (opened) transferEnded()
    }
}
