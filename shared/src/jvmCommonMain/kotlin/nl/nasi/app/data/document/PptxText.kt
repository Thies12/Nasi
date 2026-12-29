package nl.nasi.app.data.document

import org.w3c.dom.Element

private const val EMU_PER_POINT = 12_700.0

/** De tekst van een vorm. [inherited] zijn de lijststijlen van dichtbij naar ver (vorm, layout, master). */
internal class PptxText(
    private val theme: PptxTheme,
    private val slideWidth: Double,
    private val inherited: List<Element>,
    private val bullets: Boolean,
) {
    fun html(body: Element): String = body.children("p").joinToString("") { paragraph(it) }

    private fun paragraph(paragraph: Element): String {
        val own = paragraph.child("pPr")
        val level = (own?.int("lvl") ?: 0).coerceIn(0, 8)
        val styles = listOfNotNull(own) + inherited.mapNotNull { it.child("lvl${level + 1}pPr") }
        val defaults = styles.mapNotNull { it.child("defRPr") }
        val align = when (styles.firstNotNullOfOrNull { it.attr("algn") }) {
            "ctr" -> "center"
            "r" -> "right"
            "just" -> "justify"
            else -> "left"
        }
        var content = paragraph.children().joinToString("") {
            when (it.tag) {
                "r", "fld" -> run(it, defaults)
                "br" -> "<br>"
                else -> ""
            }
        }
        val marker = styles.firstNotNullOfOrNull { style ->
            when {
                style.child("buNone") != null -> ""
                style.child("buChar") != null -> style.child("buChar")?.attr("char")
                style.child("buAutoNum") != null -> "•"
                else -> null
            }
        } ?: if (bullets) "•" else ""
        val size = (paragraph.children("r").firstOrNull()?.child("rPr")?.int("sz")
            ?: paragraph.child("endParaRPr")?.int("sz")
            ?: defaults.firstNotNullOfOrNull { it.int("sz") } ?: 1800).coerceIn(100, 40_000)
        if (content.isEmpty()) content = "&nbsp;" else if (marker.isNotEmpty()) content = escapeHtml(marker) + " " + content
        val indent = if (level > 0) "padding-left:${level * 1.2}em;" else ""
        return "<p style=\"text-align:$align;font-size:${fontSize(size)};$indent\">$content</p>"
    }

    private fun run(run: Element, defaults: List<Element>): String {
        val text = escapeHtml(run.child("t")?.textContent.orEmpty())
        val chain = listOfNotNull(run.child("rPr")) + defaults
        val css = StringBuilder()
        chain.firstNotNullOfOrNull { it.int("sz") }?.let { css.append("font-size:").append(fontSize(it.coerceIn(100, 40_000))).append(';') }
        if (chain.firstNotNullOfOrNull { it.attr("b") } in listOf("1", "true")) css.append("font-weight:bold;")
        if (chain.firstNotNullOfOrNull { it.attr("i") } in listOf("1", "true")) css.append("font-style:italic;")
        if (chain.firstNotNullOfOrNull { it.attr("u") }.let { it != null && it != "none" }) css.append("text-decoration:underline;")
        chain.firstNotNullOfOrNull { theme.color(it.child("solidFill")) }?.let { css.append("color:").append(it).append(';') }
        return "<span style=\"$css\">$text</span>"
    }

    /** [size] is in honderdsten van een punt. */
    private fun fontSize(size: Int): String = slideSize(size / 100.0 * EMU_PER_POINT / slideWidth)
}
