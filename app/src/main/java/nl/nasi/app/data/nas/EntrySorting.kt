package nl.nasi.app.data.nas

/** Sorteert namen zoals mensen dat doen: hoofdletters tellen niet en "2" komt voor "10". */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            if (a[i].isDigit() && b[j].isDigit()) {
                val first = digitsFrom(a, i)
                val second = digitsFrom(b, j)
                val result = compareNumbers(first, second)
                if (result != 0) return result
                i += first.length
                j += second.length
            } else {
                val result = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
                if (result != 0) return result
                i++
                j++
            }
        }
        val rest = (a.length - i).compareTo(b.length - j)
        return if (rest != 0) rest else a.compareTo(b)
    }

    private fun digitsFrom(text: String, start: Int): String {
        var end = start
        while (end < text.length && text[end].isDigit()) end++
        return text.substring(start, end)
    }

    private fun compareNumbers(a: String, b: String): Int {
        val first = a.trimStart('0')
        val second = b.trimStart('0')
        val length = first.length.compareTo(second.length)
        return if (length != 0) length else first.compareTo(second)
    }
}

/** Mappen eerst, daarna op naam. */
fun List<NasEntry>.sortedForDisplay(): List<NasEntry> =
    sortedWith(compareByDescending<NasEntry> { it.isFolder }.thenBy(NaturalOrder) { it.name })
