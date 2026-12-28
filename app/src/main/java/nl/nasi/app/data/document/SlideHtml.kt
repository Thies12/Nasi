package nl.nasi.app.data.document

/** Plek op een dia, in de maat van het bestand zelf. */
internal data class Frame(val x: Double, val y: Double, val width: Double, val height: Double)

/** Een vlak op zijn eigen plek, in procenten van de dia. */
internal fun boxHtml(frame: Frame, slideWidth: Double, slideHeight: Double, css: String, content: String): String {
    fun percent(value: Double, whole: Double) = cssNumber(value / whole * 100)
    return "<div class=\"box\" style=\"left:${percent(frame.x, slideWidth)}%;top:${percent(frame.y, slideHeight)}%;" +
        "width:${percent(frame.width, slideWidth)}%;height:${percent(frame.height, slideHeight)}%;$css\">$content</div>"
}

/** Een maat die meegroeit met de breedte van de dia; [fraction] is het deel van die breedte. */
internal fun slideSize(fraction: Double): String = "calc((100vw - 24px) * ${Math.round(fraction * 100_000) / 100_000.0})"

internal fun slideHtml(number: Int, count: Int, width: Double, height: Double, background: String, content: String): String =
    "<div class=\"slide\" style=\"height:${slideSize(height / width)};background:$background\">$content</div>" +
        "<p class=\"count\">Dia $number van $count</p>"
