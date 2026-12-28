package nl.nasi.link

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class MediaKind { MUSIC, VIDEO, PHOTO }

/** Eén nummer, film of foto; de adressen wijzen naar de telefoon zelf. */
@Serializable
data class Item(
    val url: String,
    val mime: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val artUrl: String = "",
) {
    /** Adressen horen niet in een logboek. */
    override fun toString() = "Item"
}

/** Kleuren als #RRGGBB. */
@Serializable
data class Colors(val base: String = "#104966", val on: String = "#F5EFE1", val second: String = "#DF7216")

@Serializable
sealed interface LinkMessage {
    // Telefoon naar tv.
    @Serializable @SerialName("load")
    data class Load(
        val loadId: Long,
        val kind: MediaKind,
        val items: List<Item>,
        val index: Int = 0,
        val positionMs: Long = 0,
        val colors: Colors = Colors(),
        val paused: Boolean = false,
    ) : LinkMessage

    @Serializable @SerialName("play") data object Play : LinkMessage
    @Serializable @SerialName("pause") data object Pause : LinkMessage
    @Serializable @SerialName("seek") data class Seek(val positionMs: Long) : LinkMessage
    @Serializable @SerialName("playAt") data class PlayAt(val index: Int) : LinkMessage
    @Serializable @SerialName("next") data object Next : LinkMessage
    @Serializable @SerialName("previous") data object Previous : LinkMessage
    @Serializable @SerialName("volume") data class SetVolume(val volume: Float) : LinkMessage
    @Serializable @SerialName("stop") data object Stop : LinkMessage
    @Serializable @SerialName("ping") data object Ping : LinkMessage

    // Tv naar telefoon.
    @Serializable @SerialName("status")
    data class Status(
        val kind: MediaKind? = null,
        val index: Int = 0,
        val positionMs: Long = 0,
        val durationMs: Long = 0,
        val playing: Boolean = false,
        val buffering: Boolean = false,
        val volume: Float = 0f,
        val loadId: Long = 0,
        val error: String? = null,
        val ended: Boolean = false,
    ) : LinkMessage

    @Serializable @SerialName("closed") data class Closed(val reason: String = "") : LinkMessage
}

private val json = Json {
    ignoreUnknownKeys = true
    classDiscriminator = "t"
    encodeDefaults = true
}

fun encodeMessage(message: LinkMessage): ByteArray =
    json.encodeToString(LinkMessage.serializer(), message).toByteArray(Charsets.UTF_8)

/** Null bij een onbekend soort bericht (van een nieuwere versie) of onzin. */
fun decodeMessage(bytes: ByteArray): LinkMessage? =
    runCatching { json.decodeFromString(LinkMessage.serializer(), String(bytes, Charsets.UTF_8)) }.getOrNull()

/** Past de wachtrij niet in één bericht, dan een kleiner venster rond het gekozen nummer. */
fun fitLoad(load: LinkMessage.Load, maxBytes: Int = Link.MAX_FRAME - 64): Pair<LinkMessage.Load, Int> {
    var from = 0
    var current = load
    while (current.items.size > 1 && encodeMessage(current).size > maxBytes) {
        val size = current.items.size * 3 / 4
        val start = (current.index - size / 2).coerceIn(0, current.items.size - size)
        from += start
        current = current.copy(items = current.items.subList(start, start + size), index = current.index - start)
    }
    return current to from
}
