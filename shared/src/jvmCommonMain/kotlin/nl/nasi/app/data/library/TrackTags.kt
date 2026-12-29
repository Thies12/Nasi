package nl.nasi.app.data.library

import kotlinx.serialization.Serializable

/** Wat in een muziekbestand staat. [modified] en [size] zeggen bij welke versie van het bestand. */
@Serializable
data class TrackTags(
    val modified: Long = 0,
    val size: Long = 0,
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val track: Int? = null,
    val disc: Int? = null,
    val year: Int? = null,
    val durationMs: Long? = null,
)
