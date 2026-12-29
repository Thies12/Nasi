package nl.nasi.app.playback

import kotlinx.coroutines.flow.StateFlow
import nl.nasi.app.data.nas.NasEntry

/** Zelfde waarden als in Media3. */
object RepeatMode {
    const val OFF = 0
    const val ONE = 1
    const val ALL = 2
}

data class MusicState(
    /** null als er geen muziek klaarstaat. */
    val current: NasEntry? = null,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    /** Wil afspelen, ook als het volgende nummer nog geladen wordt. */
    val wantsPlay: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = RepeatMode.OFF,
    val queue: List<NasEntry> = emptyList(),
    val index: Int = 0,
    /** De echte buren in de wachtrij, ook met shuffle; null als er geen is. */
    val previousIndex: Int? = null,
    val nextIndex: Int? = null,
    val error: String? = null,
)

/** Wat de schermen met de muziekspeler doen; op elk apparaat een eigen speler erachter. */
interface MusicPlayer {
    val state: StateFlow<MusicState>
    val position: Long
    val duration: Long

    fun togglePlay()
    fun next()
    fun previous()
    fun seekTo(position: Long)
    fun playAt(index: Int)
    fun toggleShuffle()
    fun nextRepeatMode()

    /** Stopt en leegt de wachtrij. */
    fun stop()
}
