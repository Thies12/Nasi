package nl.nasi.app.data.update

private val LINK = Regex("""!?\[([^\]]*)]\([^)]*\)""")
private val HEADING = Regex("""(?m)^[ \t]{0,3}#{1,6}[ \t]+""")
private val QUOTE = Regex("""(?m)^[ \t]{0,3}>[ \t]?""")
private val BULLET = Regex("""(?m)^([ \t]*)[-*+][ \t]+""")
private val BOLD = Regex("""(\*\*|__)(?=\S)(.+?)(?<=\S)\1""")
private val ITALIC = Regex("""(?<![\p{L}\d*_])([*_])(?=[^\s*_])(.+?)(?<=[^\s*_])\1(?![\p{L}\d*_])""")
private val CODE = Regex("""`+([^`]*)`+""")

/** De uitleg bij een uitgave staat in markdown; dit is de gewone tekst zonder de tekens. */
fun plainNotes(markdown: String): String {
    var text = markdown.replace("\r\n", "\n")
    text = LINK.replace(text, "$1")
    text = HEADING.replace(text, "")
    text = QUOTE.replace(text, "")
    text = BULLET.replace(text, "$1• ")
    text = BOLD.replace(text, "$2")
    text = ITALIC.replace(text, "$2")
    text = CODE.replace(text, "$1")
    return text.trim()
}
