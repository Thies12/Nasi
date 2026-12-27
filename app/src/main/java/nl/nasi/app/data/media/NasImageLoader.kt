package nl.nasi.app.data.media

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.crossfade
import nl.nasi.app.data.nas.NasClient
import okio.Path.Companion.toOkioPath

/** Een Coil-lader die `model = nasEntry` begrijpt. */
fun createNasImageLoader(context: Context, client: () -> NasClient?): ImageLoader =
    ImageLoader.Builder(context)
        .components {
            add(NasImageKeyer(client))
            add(NasImageFetcher.Factory(client))
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("thumbnails").toOkioPath())
                .maxSizeBytes(512L * 1024 * 1024)
                .build()
        }
        .crossfade(true)
        .build()
