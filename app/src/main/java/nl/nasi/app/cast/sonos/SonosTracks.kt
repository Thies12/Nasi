package nl.nasi.app.cast.sonos

import androidx.media3.common.MediaItem

/** Wat de rest van het casten maakt, in de vorm voor de speaker. */
fun sonosTrack(media: MediaItem) = SonosTrack(
    url = media.localConfiguration?.uri?.toString().orEmpty(),
    mimeType = media.localConfiguration?.mimeType ?: "audio/mpeg",
    title = media.mediaMetadata.title?.toString().orEmpty(),
    artist = media.mediaMetadata.artist?.toString().orEmpty(),
    album = media.mediaMetadata.albumTitle?.toString().orEmpty(),
    artUrl = media.mediaMetadata.artworkUri?.toString().orEmpty(),
    durationMs = media.mediaMetadata.durationMs ?: 0,
)
