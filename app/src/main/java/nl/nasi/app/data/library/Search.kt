package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import java.lang.ref.SoftReference
import java.util.concurrent.ConcurrentHashMap

/** De volgorde hier is de volgorde van de groepen op het scherm. */
enum class ResultType { ARTIST, ALBUM, SONG, SERIES, VIDEO, HOME_VIDEO, PHOTO, FOLDER, DOCUMENT }

/** Eén vindbaar ding. [ref] is waar het om gaat (Artist, Album, Track, Series, Video of NasEntry). */
class SearchDoc(
    val type: ResultType,
    title: String,
    val folder: NasPath,
    val recency: Long,
    val ref: Any,
    extra: String = "",
    /** De genormaliseerde map; geef hem mee om hem tussen bestanden uit dezelfde map te delen. */
    place: String = normalize(folder.path),
) {
    // Bij een bestand is de titel zijn naam; die niet apart bewaren scheelt veel bij honderdduizenden.
    private val given = title.takeUnless { ref is NasEntry && ref.name == title }
    val title: String get() = given ?: (ref as NasEntry).name
    internal val name = normalize(title)
    // Een artiest vind je op naam, niet op de map waar toevallig een nummer van hem staat.
    private val extra = if (type == ResultType.ARTIST) "" else normalize(extra)
    private val place = if (type == ResultType.ARTIST) "" else place

    /** [word] is één woord: in naam, extra of map. Los bewaard, want samen kost het veel geheugen. */
    internal operator fun contains(word: String): Boolean = word in name || word in extra || word in place

    internal fun words(): List<String> = name.split(' ') + extra.split(' ') + place.split(' ')
}

private const val FEW = 5
private const val TYPO_LENGTH = 5

/** Zoveel treffers per soort zijn er hooguit; meer toont geen scherm. */
private const val MOST_PER_TYPE = 1_000

/** Tot zoveel dingen blijven ze klaarstaan; bij meer worden ze per zoekopdracht gemaakt, anders past het niet. */
private const val KEEP_UP_TO = 100_000

private val BEST_FIRST =
    compareByDescending<Pair<Int, SearchDoc>> { it.first }.thenByDescending { it.second.recency }

/** De beste treffers per soort, zonder ze allemaal vast te houden. */
private class Hits {
    private val byType = HashMap<ResultType, ArrayList<Pair<Int, SearchDoc>>>()
    var size = 0
        private set

    fun add(score: Int, doc: SearchDoc) {
        size++
        val list = byType.getOrPut(doc.type) { ArrayList() }
        list.add(score to doc)
        if (list.size >= 2 * MOST_PER_TYPE) trim(list)
    }

    fun all(): List<Pair<Int, SearchDoc>> = byType.values.onEach(::trim).flatten()

    private fun trim(list: ArrayList<Pair<Int, SearchDoc>>) {
        list.sortWith(BEST_FIRST)
        if (list.size > MOST_PER_TYPE) list.subList(MOST_PER_TYPE, list.size).clear()
    }
}

class SearchIndex(val docs: Collection<SearchDoc>) {

    /** Woorden in willekeurige volgorde; beste treffers eerst. [within] beperkt tot een map en wat eronder zit. */
    fun search(query: String, within: NasPath? = null): List<SearchDoc> {
        val wanted = normalize(query)
        if (wanted.isEmpty()) return emptyList()
        val words = wanted.split(' ')
        val typos = words.any { it.length >= TYPO_LENGTH }
        val hits = Hits()
        val loose = Hits()
        for (doc in docs) {
            if (within != null && !inside(doc, within)) continue
            if (words.all { it in doc }) hits.add(score(doc, wanted, words), doc)
            // Eén tikfout mag, maar alleen als er anders weinig te zien is.
            else if (typos && hits.size < FEW && words.all { matchesLoosely(doc, it) }) loose.add(0, doc)
        }
        val found = if (hits.size < FEW) hits.all() + loose.all() else hits.all()
        return found.sortedWith(BEST_FIRST).map { it.second }
    }

    private fun inside(doc: SearchDoc, folder: NasPath): Boolean =
        doc.folder.share == folder.share &&
            (folder.isRoot || doc.folder.path == folder.path || doc.folder.path.startsWith(folder.path + "/"))

    private fun score(doc: SearchDoc, wanted: String, words: List<String>): Int {
        val name = doc.name
        return when {
            name == wanted -> 1000
            name.startsWith(wanted) -> 800
            words.all { startsWord(name, it) } -> 600
            words.all { it in name } -> 400
            else -> 200
        }
    }

    private fun startsWord(text: String, word: String): Boolean {
        var at = text.indexOf(word)
        while (at >= 0) {
            if (at == 0 || text[at - 1] == ' ') return true
            at = text.indexOf(word, at + 1)
        }
        return false
    }

    private fun matchesLoosely(doc: SearchDoc, word: String): Boolean =
        word in doc || (word.length >= TYPO_LENGTH && doc.words().any { oneTypo(it, word) })
}

/** Hooguit één letter te veel, te weinig, anders of verwisseld; het woord mag ook alleen het begin zijn. */
internal fun oneTypo(candidate: String, typed: String): Boolean {
    if (candidate.length < typed.length - 1) return false
    var i = 0
    while (i < typed.length && i < candidate.length && typed[i] == candidate[i]) i++
    if (i == typed.length) return true
    fun restFits(fromCandidate: Int, fromTyped: Int) =
        candidate.startsWith(typed.substring(minOf(fromTyped, typed.length)), minOf(fromCandidate, candidate.length))
    val swapped = i + 1 < typed.length && i + 1 < candidate.length &&
        typed[i] == candidate[i + 1] && typed[i + 1] == candidate[i] && restFits(i + 2, i + 2)
    return swapped || restFits(i + 1, i + 1) || restFits(i, i + 1) || restFits(i + 1, i)
}

fun searchIndexOf(catalog: Catalog): SearchIndex {
    val size = with(catalog) {
        artists.size + albums.size + tracks.size + series.size + videos.size + series.sumOf { it.episodes.size } +
            photos.size + folders.size + documents.size
    }
    val docs = docsOf(catalog)
    if (size <= KEEP_UP_TO) return SearchIndex(docs.toList())
    return SearchIndex(object : AbstractCollection<SearchDoc>() {
        override val size = size
        override fun iterator() = docs.iterator()
    })
}

private fun docsOf(catalog: Catalog): Sequence<SearchDoc> = sequence {
    // Elke map en zijn genormaliseerde naam maar een keer.
    val places = HashMap<NasPath, Pair<NasPath, String>>()
    fun doc(type: ResultType, title: String, folder: NasPath, recency: Long, ref: Any, extra: String = ""): SearchDoc {
        val (shared, place) = places.getOrPut(folder) { folder to normalize(folder.path) }
        return SearchDoc(type, title, shared, recency, ref, extra, place)
    }
    for (it in catalog.artists) yield(doc(ResultType.ARTIST, it.name, it.cover.path.parent!!, it.added, it))
    for (it in catalog.albums) {
        yield(doc(ResultType.ALBUM, it.title, it.tracks.first().albumFolder, it.added, it, it.artist))
    }
    for (it in catalog.tracks) {
        val extra = "${it.artist.orEmpty()} ${it.album.orEmpty()} ${it.entry.name}"
        yield(doc(ResultType.SONG, it.title, it.entry.path.parent!!, it.entry.modified, it, extra))
    }
    for (series in catalog.series) {
        // Met meer seizoensmappen is de plek van de serie de map daarboven.
        val folders = series.episodes.mapTo(HashSet()) { it.entry.path.parent!! }
        val folder = if (folders.size > 1) folders.first().parent ?: folders.first() else folders.first()
        yield(doc(ResultType.SERIES, series.title, folder, series.added, series))
    }
    for ((type, videos) in listOf(ResultType.VIDEO to catalog.films, ResultType.HOME_VIDEO to catalog.homeVideos)) {
        for (it in videos) {
            val extra = "${it.year ?: ""} ${it.entry.name}"
            yield(doc(type, it.title, it.entry.path.parent!!, it.entry.modified, it, extra))
        }
    }
    for (series in catalog.series) {
        for (it in series.episodes) {
            val title = "${series.title} S${it.season}E${it.number}" + (it.title?.let { name -> " $name" } ?: "")
            val extra = "seizoen ${it.season} aflevering ${it.number} ${it.entry.name}"
            yield(doc(ResultType.VIDEO, title, it.entry.path.parent!!, it.entry.modified, Video(it.entry, title), extra))
        }
    }
    for (it in catalog.photos) {
        yield(doc(ResultType.PHOTO, it.entry.name, it.entry.path.parent!!, it.taken, it.entry))
    }
    for (it in catalog.folders) yield(doc(ResultType.FOLDER, it.name, it.path.parent!!, it.modified, it))
    for (it in catalog.documents) yield(doc(ResultType.DOCUMENT, it.name, it.path.parent!!, it.modified, it))
}

/** De index zoals de schermen hem gebruiken. */
class Library(val catalog: Catalog = Catalog()) {
    private var cached: SoftReference<SearchIndex>? = null
    private val views = ConcurrentHashMap<String, Library>()

    /**
     * Alleen de gedeelde map [share], met alleen wat ergens thuishoort: geen hoezen tussen de foto's en geen
     * hulpbestanden. Eén keer gemaakt; vraag dit niet op de main thread.
     */
    fun forShare(share: String): Library = views.getOrPut(share) {
        val own = catalog.forShare(share)
        Library(own.copy(photos = galleryPhotos(own, share), documents = own.documents.filterNot(::isCompanion)))
    }

    /**
     * Pas opgebouwd bij de eerste zoekopdracht; vraag dit niet op de main thread. Bij een grote verzameling
     * kost dit veel: heeft de app het geheugen nodig, dan gaat hij weg en wordt hij later opnieuw gemaakt.
     */
    val search: SearchIndex
        @Synchronized get() = cached?.get() ?: searchIndexOf(catalog).also { cached = SoftReference(it) }
}
