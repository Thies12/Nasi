package nl.nasi.app.data.document

import org.w3c.dom.Element

/** De stijlen van een OpenDocument-bestand, uit content.xml en styles.xml samen. */
internal class OdfStyles(roots: List<Element>) {
    private val styles = HashMap<String, Element>()
    private val numberedLists = HashSet<String>()

    init {
        roots.flatMap { it.children("styles") + it.children("automatic-styles") }.flatMap { it.children() }.forEach {
            val name = it.attr("name") ?: return@forEach
            if (it.tag == "style") styles["${it.attr("family")}/$name"] = it
            if (it.tag == "list-style" && it.child("list-level-style-number") != null) numberedLists.add(name)
        }
    }

    fun isNumbered(listStyle: String?): Boolean = listStyle != null && listStyle in numberedLists

    /** Een eigenschap, zo nodig van de bovenliggende stijl. [group] is bijvoorbeeld "text-properties". */
    fun property(family: String, name: String?, group: String, key: String): String? {
        var style = styles["$family/$name"]
        repeat(10) {
            val current = style ?: return null
            current.child(group)?.attr(key)?.let { return it }
            style = styles["$family/${current.attr("parent-style-name")}"]
        }
        return null
    }

    /** Css voor tekst: vet, cursief, onderstreept en kleur. */
    fun textCss(family: String, name: String?): String {
        fun text(key: String) = property(family, name, "text-properties", key)
        val css = StringBuilder()
        if (text("font-weight") == "bold") css.append("font-weight:bold;")
        if (text("font-style") == "italic") css.append("font-style:italic;")
        if (text("text-underline-style").let { it != null && it != "none" }) css.append("text-decoration:underline;")
        cssColor(text("color"))?.let { css.append("color:").append(it).append(';') }
        return css.toString()
    }

    fun alignCss(name: String?): String {
        val align = when (property("paragraph", name, "paragraph-properties", "text-align")) {
            "center" -> "center"
            "end", "right" -> "right"
            "justify" -> "justify"
            else -> return ""
        }
        return "text-align:$align;"
    }
}
