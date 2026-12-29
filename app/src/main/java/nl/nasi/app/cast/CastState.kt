package nl.nasi.app.cast

import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry

/** [ready]: de tv toont een code en het invoerveld mag. */
data class PairingState(
    val id: String,
    val name: String,
    val ready: Boolean = false,
    val busy: Boolean = true,
    val error: String? = null,
)

data class CastState(
    /** Zonder Google Play-services is er geen castknop. */
    val available: Boolean = false,
    val targets: List<CastTarget> = emptyList(),
    /** null als er geen verbinding met een tv is. */
    val deviceName: String? = null,
    val kind: FileKind? = null,
    val queue: List<NasEntry> = emptyList(),
    val index: Int = 0,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val volume: Float = 0f,
    val message: String? = null,
    /** Naam van de tv zolang de verbinding nog gemaakt wordt. */
    val connecting: String? = null,
    /** Bezig met koppelen aan een Nasi TV. */
    val pairing: PairingState? = null,
    /** Verbonden met een speaker: video's en foto's gaan dan gewoon op de telefoon open. */
    val audioOnly: Boolean = false,
    /** Waarom het afspelen op de speaker stopte; blijft staan tot het getoond is. */
    val notice: String? = null,
) {
    val connected: Boolean get() = deviceName != null
    val current: NasEntry? get() = queue.getOrNull(index)
}

/** "Verbinden met ..." begint. */
fun CastState.startingWith(name: String): CastState = copy(connecting = name, message = null)

fun CastState.connectedTo(name: String, volume: Float, audioOnly: Boolean = false): CastState =
    CastState(available = available, targets = targets, deviceName = name, volume = volume, audioOnly = audioOnly)

/** De poging mislukte; wat klaarstond verdwijnt uit beeld. Zonder lopende poging verandert er niets. */
fun CastState.connectFailed(reason: String): CastState =
    if (connecting == null) this else CastState(available = available, targets = targets, message = reason)

/** Een sessie is voorbij. Loopt er al een nieuwe poging, dan blijft die staan. */
fun CastState.ended(): CastState =
    if (connecting != null) copy(deviceName = null, audioOnly = false)
    else CastState(available = available, targets = targets, message = message)
