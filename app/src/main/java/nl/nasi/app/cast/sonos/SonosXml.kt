package nl.nasi.app.cast.sonos

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

internal const val MAX_XML = 512 * 1024
private val FORBIDDEN = listOf("<!DOCTYPE", "<!ENTITY")

/**
 * Leest XML van een speaker. Null als het te groot of kapot is, of een DTD of eigen entiteiten heeft: die
 * worden nooit verwerkt.
 */
fun parseXml(text: String): Element? {
    if (text.length > MAX_XML || FORBIDDEN.any { text.contains(it, ignoreCase = true) }) return null
    return runCatching {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isExpandEntityReferences = false
        // Niet elke lezer kent deze; de controle hierboven geldt altijd.
        listOf("external-general-entities", "external-parameter-entities").forEach {
            runCatching { factory.setFeature("http://xml.org/sax/features/$it", false) }
        }
        val builder = factory.newDocumentBuilder()
        builder.setErrorHandler(null)
        builder.parse(InputSource(StringReader(text))).documentElement
    }.getOrNull()
}

/** De naam zonder voorvoegsel zoals "u:". */
val Element.localTag: String get() = tagName.substringAfter(':')

fun Element.children(): List<Element> =
    (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

/** Alle elementen met deze naam, op elke diepte, ook dit element zelf. */
fun Element.descendants(name: String): List<Element> =
    (if (localTag == name) listOf(this) else emptyList()) + children().flatMap { it.descendants(name) }

fun Element.textOf(name: String): String? = descendants(name).firstOrNull()?.textContent

/** Tekst veilig in XML zetten; tekens die XML niet kent vallen weg. */
fun escapeXml(text: String): String = buildString {
    for (char in text) {
        when (char) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            '\t', '\n', '\r' -> append(char)
            else -> if (char >= ' ' && char != '￾' && char != '￿') append(char)
        }
    }
}
