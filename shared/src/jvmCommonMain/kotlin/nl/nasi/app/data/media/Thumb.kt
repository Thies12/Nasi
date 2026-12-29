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
fun cacheKey(user: String?, entry: NasEntry): String = with(entry) {
    "$user|${path.toUriString()}|$modified|$size"
}

/** Zelfde als [scaledSize], voor de beeldmaker van de app. */
fun scaledTo(width: Int, height: Int, longest: Int): Pair<Int, Int> = scaledSize(width, height, longest)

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

/** Sleuteldelen in de cache: het voorproefje, "geen ingebakken miniatuur" en "zeker geen plaatje". */
internal const val QUICK = "snel"
internal const val NO_QUICK = "geensnel"
internal const val NO_PICTURE = "geen"

/** Waar een voorproefje vandaan komt: nergens, uit de cache, of uit het begin van het bestand. */
internal enum class QuickSource { NONE, SMALL, QUICK_STORED, READ }

/** [has] zegt of dit sleuteldeel al in de cache staat. */
internal fun quickSource(entry: NasEntry, has: (String) -> Boolean): QuickSource = when {
    has(NO_PICTURE) -> QuickSource.NONE
    has("$SMALL_THUMB") -> QuickSource.SMALL
    has(QUICK) -> QuickSource.QUICK_STORED
    has(NO_QUICK) || !mayHavePreview(entry) -> QuickSource.NONE
    else -> QuickSource.READ
}

/** Alleen in een JPEG wordt naar een ingebakken miniatuur gezocht. */
internal fun mayHavePreview(entry: NasEntry): Boolean =
    entry.name.substringAfterLast('.').lowercase().let { it == "jpg" || it == "jpeg" }

/** Zonder datum en grootte is een latere versie van het bestand niet te herkennen. */
internal fun canMark(entry: NasEntry): Boolean = entry.modified != 0L || entry.size != 0L

/**
 * Is de ingebakken miniatuur ([width] x [height]) groot genoeg en heeft hij vanzelf de verhouding van de echte
 * foto, dan is hij meteen de kleine. Moest er bijgesneden worden, of zijn de echte maten niet bekend, dan komt
 * de scherpe nog. Een hoes wordt altijd helemaal gelezen.
 */
internal fun replacesSmall(entry: NasEntry, width: Int, height: Int, realWidth: Int, realHeight: Int): Boolean =
    maxOf(width, height) >= SMALL_THUMB && !isCover(entry) && sameShape(width, height, realWidth, realHeight)

/** Dezelfde verhouding op hooguit 2% na; onbekende maten tellen niet als hetzelfde. */
private fun sameShape(width: Int, height: Int, realWidth: Int, realHeight: Int): Boolean =
    realWidth > 0 && realHeight > 0 && cropFor(width, height, realWidth, realHeight) == Crop(0, 0, width, height)

/** Of voor een miniatuur eerst het begin van de foto geprobeerd wordt, voor het hele bestand gehaald wordt. */
internal fun readsStartFirst(entry: NasEntry, large: Boolean, hasOriginal: Boolean): Boolean =
    !large && !hasOriginal && !isCover(entry) && mayHavePreview(entry)
