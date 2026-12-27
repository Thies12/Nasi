package nl.nasi.app.data.media

import android.media.MediaMetadataRetriever
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry

/** Leest de gegevens uit een muziekbestand; alleen de stukken die daarvoor nodig zijn. */
internal fun readTrackTags(client: NasClient, entry: NasEntry): TrackTags =
    NasMediaDataSource(client.openRead(entry.path)).use { source ->
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(source)
            fun text(key: Int) = retriever.extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }
            fun number(key: Int) = text(key)?.substringBefore('/')?.trim()?.toIntOrNull()
            TrackTags(
                title = text(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = text(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                albumArtist = text(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = text(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                track = number(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER),
                disc = number(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER),
                year = number(MediaMetadataRetriever.METADATA_KEY_YEAR)?.takeIf { it in 1900..2100 },
                durationMs = text(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
            )
        } finally {
            retriever.release()
        }
    }
