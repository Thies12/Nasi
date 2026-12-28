package nl.nasi.app.data.media

import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry

/** Langste zijde van de kleine en de grote miniatuur. */
const val SMALL_THUMB = 320
const val LARGE_THUMB = 720

/** Tot zoveel pixels in beeld is de kleine scherp genoeg. */
private const val SMALL_UP_TO = 340

private val COVER_NAMES = setOf("poster", "cover", "folder", "movie")

/**
 * Vraag om een verkleind plaatje bij [entry]; welke maat volgt uit hoe groot het in beeld komt.
 * Alleen een [NasEntry] als model is het origineel.
 */
data class Thumb(val entry: NasEntry)

internal fun needsLarge(width: Int, height: Int): Boolean = maxOf(width, height) > SMALL_UP_TO

/** Een hoes of poster: die komt ook groot in de bak, dus dan meteen beide maten bewaren. */
internal fun isCover(entry: NasEntry): Boolean {
    if (entry.kind != FileKind.IMAGE) return true
    val base = entry.name.substringBeforeLast('.').lowercase()
    return base in COVER_NAMES || base.endsWith("-poster")
}

/**
 * Verandert het bestand of de persoon, dan verandert de sleutel. Het adres van de NAS zit er niet in, zodat
 * thuis en onderweg dezelfde plaatjes gelden: zelfde map, datum op de milliseconde en grootte is hetzelfde bestand.
 */
internal fun cacheKey(user: String?, entry: NasEntry): String = with(entry) {
    "$user|${path.toUriString()}|$modified|$size"
}

/** De maat met [longest] als langste zijde; nooit groter dan het origineel. */
internal fun scaledSize(width: Int, height: Int, longest: Int): Pair<Int, Int> {
    val side = maxOf(width, height)
    if (side <= longest) return width to height
    fun scaled(value: Int) = ((value.toLong() * longest + side / 2) / side).toInt().coerceAtLeast(1)
    return scaled(width) to scaled(height)
}

/**
 * Haalt een plaatje uit een bestand met [extract]. Null betekent: er is zeker geen. Ging er onderweg iets mis
 * met lezen ([readError]), dan komt die fout naar buiten; de uitkomst zegt dan niets.
 */
internal fun <T> artworkOf(readError: () -> Throwable?, extract: () -> T?): T? {
    val found = try {
        extract()
    } catch (error: RuntimeException) {
        throw readError() ?: error
    }
    if (found == null) readError()?.let { throw it }
    return found
}
