package nl.nasi.app.data.nas

/** "foto.jpg", "foto (1).jpg", "foto (2).jpg" ... */
object NameCollision {
    fun candidate(name: String, attempt: Int): String {
        if (attempt == 0) return name
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return "$name ($attempt)"
        return "${name.substring(0, dot)} ($attempt)${name.substring(dot)}"
    }
}
