package nl.nasi.app.data.document

import org.w3c.dom.Element

/** De kleuren van het thema, voor verwijzingen zoals "accent1" en "tx1". */
internal class PptxTheme(theme: Element?) {
    private val colors: Map<String, String> = theme?.path("themeElements", "clrScheme")?.children().orEmpty()
        .mapNotNull { entry ->
            val value = entry.child("srgbClr")?.attr("val") ?: entry.child("sysClr")?.attr("lastClr")
            value?.let { entry.tag to it }
        }.toMap()

    /** De kleur binnen bijvoorbeeld een solidFill, of null. */
    fun color(parent: Element?): String? {
        val element = parent?.children()?.firstOrNull { it.tag in listOf("srgbClr", "schemeClr", "sysClr", "prstClr") }
            ?: return null
        val raw = when (element.tag) {
            "srgbClr" -> element.attr("val")
            "sysClr" -> element.attr("lastClr")
            "prstClr" -> when (element.attr("val")) {
                "black" -> "000000"
                "white" -> "FFFFFF"
                else -> null
            }
            else -> scheme(element.attr("val"))
        }
        val color = cssColor(raw) ?: return null
        return lighten(color, element)
    }

    fun scheme(name: String?): String? = colors[
        when (name) {
            "bg1" -> "lt1"
            "tx1" -> "dk1"
            "bg2" -> "lt2"
            "tx2" -> "dk2"
            else -> name
        }
    ]

    /** Benadering van lumMod en lumOff: donkerder of lichter. */
    private fun lighten(color: String, element: Element): String {
        val scale = element.child("lumMod")?.int("val")
        val offset = element.child("lumOff")?.int("val")
        if (scale == null && offset == null) return color
        val channels = listOf(1, 3, 5).map { color.substring(it, it + 2).toInt(16) }
        return "#" + channels.joinToString("") {
            val value = it * (scale ?: 100_000) / 100_000.0 + 255 * (offset ?: 0) / 100_000.0
            "%02x".format(value.toInt().coerceIn(0, 255))
        }
    }
}
