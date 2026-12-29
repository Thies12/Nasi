package nl.nasi.app.ui.shell

import java.net.URLEncoder

internal actual fun encodePart(text: String): String =
    URLEncoder.encode(text, "UTF-8").replace("+", "%20").replace("%21", "!").replace("%27", "'")
        .replace("%28", "(").replace("%29", ")").replace("%7E", "~")
