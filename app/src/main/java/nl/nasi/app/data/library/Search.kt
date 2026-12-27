package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/** De volgorde hier is de volgorde van de groepen op het scherm. */
enum class ResultType { ARTIST, ALBUM, SONG, SERIES, VIDEO, PHOTO, FOLDER, DOCUMENT }

/** Eén vindbaar ding. [ref] is waar het om gaat (Artist, Album, Track, Series, Video of NasEntry). */
class SearchDoc(
    val type: ResultType,
    val title: String,
    val folder: NasPath,
    val recency: Long,
    val ref: Any,
    extra: String = "",
) {
    internal val name = normalize(title)
    // Een artiest vind je op naam, niet op de map waar toevallig een nummer van hem staat.
    internal val text = normalize(if (type == ResultType.ARTIST) title else "$title $extra ${folder.path}")
    internal val words by lazy { text.split(' ') }
}

private const val FEW = 5
private const val TYPO_LENGTH = 5

class SearchIndex(val docs: List<SearchDoc>) {

    /** Woorden in willekeurige volgorde; beste treffers eerst. [within] beperkt tot een map en wat eronder zit. */
    fun search(query: String, within: NasPath? = null): List<SearchDoc> {
        val wanted = normalize(query)
        if (wanted.isEmpty()) return emptyList()
        val words = wanted.split(' ')
        val scope = if (within == null) docs else docs.filter { inside(it, within) }
        val hits = ArrayList<Pair<Int, SearchDoc>>()
        for (doc in scope) {
            if (words.all { it in doc.text }) hits.add(score(doc, wanted, words) to doc)
        }
        // Eén tikfout mag, maar alleen als er anders weinig te zien is.
        if (hits.size < FEW && words.any { it.length >= TYPO_LENGTH }) {
            val found = hits.mapTo(HashSet()) { it.second }
            for (doc in scope) {
                if (doc !in found && words.all { matchesLoosely(doc, it) }) hits.add(0 to doc)
            }
        }
        hits.sortWith(compareByDescending<Pair<Int, SearchDoc>> { it.first }.thenByDescending { it.second.recency })
        return hits.map { it.second }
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
        word in doc.text || (word.length >= TYPO_LENGTH && doc.words.any { oneTypo(it, word) })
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
    val docs = ArrayList<SearchDoc>()
    catalog.artists.forEach { docs.add(SearchDoc(ResultType.ARTIST, it.name, it.cover.path.parent!!, it.added, it)) }
    catalog.albums.forEach {
        docs.add(SearchDoc(ResultType.ALBUM, it.title, it.tracks.first().albumFolder, it.added, it, it.artist))
    }
    catalog.tracks.forEach {
        val extra = "${it.artist.orEmpty()} ${it.album.orEmpty()} ${it.entry.name}"
        docs.add(SearchDoc(ResultType.SONG, it.title, it.entry.path.parent!!, it.entry.modified, it, extra))
    }
    catalog.series.forEach { series ->
        // Met meer seizoensmappen is de plek van de serie de map daarboven.
        val folders = series.episodes.mapTo(HashSet()) { it.entry.path.parent!! }
        val folder = if (folders.size > 1) folders.first().parent ?: folders.first() else folders.first()
        docs.add(SearchDoc(ResultType.SERIES, series.title, folder, series.added, series))
    }
    catalog.videos.forEach {
        val extra = "${it.year ?: ""} ${it.entry.name}"
        docs.add(SearchDoc(ResultType.VIDEO, it.title, it.entry.path.parent!!, it.entry.modified, it, extra))
    }
    catalog.series.forEach { series ->
        series.episodes.forEach {
            val title = "${series.title} S${it.season}E${it.number}" + (it.title?.let { name -> " $name" } ?: "")
            val extra = "seizoen ${it.season} aflevering ${it.number} ${it.entry.name}"
            docs.add(SearchDoc(ResultType.VIDEO, title, it.entry.path.parent!!, it.entry.modified, Video(it.entry, title), extra))
        }
    }
    fun files(type: ResultType, entries: List<NasEntry>) = entries.forEach {
        docs.add(SearchDoc(type, it.name, it.path.parent!!, it.modified, it))
    }
    catalog.photos.forEach {
        docs.add(SearchDoc(ResultType.PHOTO, it.entry.name, it.entry.path.parent!!, it.taken, it.entry))
    }
    files(ResultType.FOLDER, catalog.folders)
    files(ResultType.DOCUMENT, catalog.documents)
    return SearchIndex(docs)
}

/** De index zoals de schermen hem gebruiken. */
class Library(val catalog: Catalog = Catalog()) {
    /** Pas opgebouwd bij de eerste zoekopdracht; vraag dit niet op de main thread. */
    val search: SearchIndex by lazy { searchIndexOf(catalog) }
}
