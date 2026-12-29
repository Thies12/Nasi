package nl.nasi.app.data.document

import org.w3c.dom.Element

private const val MAX_SLIDES = 200
private val LENGTH = Regex("(-?[0-9]*\\.?[0-9]+)(cm|mm|in|pt|pc|px)?")

/** Maat in punten. */
private fun points(value: String?): Double? {
    val match = LENGTH.matchEntire(value?.trim() ?: return null) ?: return null
    val number = match.groupValues[1].toDoubleOrNull() ?: return null
    return number * when (match.groupValues[2]) {
        "cm" -> 28.3465
        "mm" -> 2.83465
        "in" -> 72.0
        "pc" -> 12.0
        "px" -> 0.75
        else -> 1.0
    }
}

private class Show(val styles: OdfStyles, val text: OdfText, val width: Double, val height: Double)

internal fun odpBody(zip: ZipPackage): String {
    val content = zip.requireXml("content.xml")
    val styleRoot = zip.xml("styles.xml")
    val styles = OdfStyles(listOfNotNull(styleRoot, content))
    val masters = styleRoot?.child("master-styles")?.children("master-page").orEmpty().associateBy { it.attr("name") }
    val layouts = styleRoot?.child("automatic-styles")?.children("page-layout").orEmpty().associateBy { it.attr("name") }
    val pages = content.path("body", "presentation")?.children("page")
        ?: throw DocumentException("Dit document is leeg of beschadigd.")
    val slides = pages.take(MAX_SLIDES).mapIndexed { index, page ->
        val master = masters[page.attr("master-page-name")]
        val size = layouts[master?.attr("page-layout-name")]?.child("page-layout-properties")
        val width = points(size?.attr("page-width"))?.takeIf { it > 0 } ?: 793.7
        val height = points(size?.attr("page-height"))?.takeIf { it > 0 } ?: 595.3
        val show = Show(styles, OdfText(zip, styles), width, height)
        // Van de master alleen de versiering, niet de lege plekken voor titel en tekst.
        val shapes = master?.children().orEmpty().filter { it.attr("class") == null } + page.children()
        val body = shapes.joinToString("") { shape(show, it, 0) }
        slideHtml(index + 1, pages.size, width, height, background(styles, page, master), body)
    }.joinToString("")
    val notice = if (pages.size > MAX_SLIDES) "<p class=\"count\">Alleen de eerste $MAX_SLIDES dia's worden getoond.</p>" else ""
    return slides + notice
}

private fun background(styles: OdfStyles, page: Element, master: Element?): String {
    for (name in listOfNotNull(page.attr("style-name"), master?.attr("style-name"))) {
        val fill = styles.property("drawing-page", name, "drawing-page-properties", "fill") ?: continue
        if (fill != "solid") continue
        cssColor(styles.property("drawing-page", name, "drawing-page-properties", "fill-color"))?.let { return it }
    }
    return "#ffffff"
}

private fun shape(show: Show, element: Element, depth: Int): String {
    if (element.tag == "g") {
        return if (depth > 8) "" else element.children().joinToString("") { shape(show, it, depth + 1) }
    }
    if (element.tag !in listOf("frame", "custom-shape", "rect", "ellipse", "circle")) return ""
    val frame = Frame(
        points(element.attr("x")) ?: return "",
        points(element.attr("y")) ?: return "",
        points(element.attr("width")) ?: return "",
        points(element.attr("height")) ?: return "",
    )
    val family = if (element.attr("class") != null) "presentation" else "graphic"
    // Bij class gebruikt het bestand presentation:style-name, anders draw:style-name.
    val name = element.attr("style-name")
    fun graphic(key: String) = show.styles.property(family, name, "graphic-properties", key)
    val css = StringBuilder(show.styles.textCss(family, name))
    if (graphic("fill") == "solid") cssColor(graphic("fill-color"))?.let { css.append("background:").append(it).append(';') }
    if (element.tag == "ellipse" || element.tag == "circle") css.append("border-radius:50%;")
    // Standaard 18 punt, titels groter.
    val size = if (element.attr("class") == "title") 36.0 else 18.0
    css.append("font-size:").append(slideSize(size / show.width)).append(';')
    val content = if (element.tag == "frame") show.text.frame(element) else show.text.blocks(element)
    return boxHtml(frame, show.width, show.height, css.toString(), content)
}
