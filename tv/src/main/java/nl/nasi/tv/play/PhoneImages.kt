package nl.nasi.tv.play

import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import nl.nasi.tv.BuildConfig
import nl.nasi.tv.logic.extraHosts
import nl.nasi.tv.logic.urlAllowed
import okio.Buffer
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI

private const val MAX_IMAGE = 20 * 1024 * 1024

/** Een plaatje bij de telefoon; alleen ontstaan uit een gecontroleerde opdracht. */
data class PhoneUrl(val url: String)

private class PhoneFetcher(private val data: PhoneUrl, private val options: Options) : Fetcher {
    override suspend fun fetch() = runInterruptible(Dispatchers.IO) {
        // Het adres is al bij de opdracht gecontroleerd; hier nogmaals op soort en zonder doorverwijzen.
        val host = URI(data.url).host?.removeSurrounding("[", "]")
        val connection = openGuarded(data.url, 0) { urlAllowed(it, host, extraHosts(BuildConfig.DEBUG)) }
        try {
            val bytes = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            connection.inputStream.use { input ->
                while (true) {
                    val count = input.read(chunk)
                    if (count < 0) break
                    bytes.write(chunk, 0, count)
                    if (bytes.size() > MAX_IMAGE) throw IOException("Plaatje te groot")
                }
            }
            SourceFetchResult(
                ImageSource(Buffer().write(bytes.toByteArray()), options.fileSystem), null, DataSource.NETWORK,
            )
        } finally {
            connection.disconnect()
        }
    }

    class Factory : Fetcher.Factory<PhoneUrl> {
        override fun create(data: PhoneUrl, options: Options, imageLoader: ImageLoader): Fetcher =
            PhoneFetcher(data, options)
    }
}

fun phoneImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
    .components {
        add(PhoneFetcher.Factory())
        add(Keyer<PhoneUrl> { data, _ -> data.url })
    }
    .build()
