package nl.nasi.tv

import androidx.media3.common.Player
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import nl.nasi.link.Colors

enum class Screen { IDLE, PAIR, MUSIC, VIDEO, PHOTO }

/** Alles wat op het scherm staat. [cover] en [photo] zijn iets dat Coil kan laden. */
data class TvUi(
    val screen: Screen = Screen.IDLE,
    val deviceName: String = "",
    val code: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val cover: Any? = null,
    val photo: Any? = null,
    val next: String = "",
    val colors: Colors = Colors(),
    val playing: Boolean = false,
    val paused: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val message: String? = null,
    val keepOn: Boolean = false,
)

/** Wat de afstandsbediening kan. */
interface Remote {
    fun toggle()
    fun left()
    fun right()
    fun back()
}

/** De schakel tussen de dienst en het scherm; beide leven in hetzelfde proces. */
object TvHub {
    val ui = MutableStateFlow(TvUi())
    val player = MutableStateFlow<Player?>(null)

    /** Het scherm mag dicht. */
    val finish = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    @Volatile
    var remote: Remote? = null
}
