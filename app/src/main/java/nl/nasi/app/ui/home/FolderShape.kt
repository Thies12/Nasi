package nl.nasi.app.ui.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path

/** De achterkant van de map, met een tab linksboven. */
internal fun folderBack(size: Size, radius: Float): Path = Path().apply {
    val top = size.height * 0.22f
    val body = size.height * 0.32f
    moveTo(0f, top + radius)
    quadraticTo(0f, top, radius, top)
    lineTo(size.width * 0.36f, top)
    cubicTo(size.width * 0.44f, top, size.width * 0.44f, body, size.width * 0.52f, body)
    lineTo(size.width - radius, body)
    quadraticTo(size.width, body, size.width, body + radius)
    lineTo(size.width, size.height - radius)
    quadraticTo(size.width, size.height, size.width - radius, size.height)
    lineTo(radius, size.height)
    quadraticTo(0f, size.height, 0f, size.height - radius)
    close()
}

/** De voorkant, met een zachte golf in de bovenrand. */
internal fun folderFront(size: Size, radius: Float): Path = Path().apply {
    val low = size.height * 0.54f
    val high = size.height * 0.46f
    moveTo(0f, low + radius)
    quadraticTo(0f, low, radius, low)
    lineTo(size.width * 0.38f, low)
    cubicTo(size.width * 0.52f, low, size.width * 0.52f, high, size.width * 0.66f, high)
    lineTo(size.width - radius, high)
    quadraticTo(size.width, high, size.width, high + radius)
    lineTo(size.width, size.height - radius)
    quadraticTo(size.width, size.height, size.width - radius, size.height)
    lineTo(radius, size.height)
    quadraticTo(0f, size.height, 0f, size.height - radius)
    close()
}
