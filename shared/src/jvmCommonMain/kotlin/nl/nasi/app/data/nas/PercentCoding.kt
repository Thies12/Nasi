package nl.nasi.app.data.nas

import java.io.ByteArrayOutputStream

/** Procentcodering voor één deel van een adres (UTF-8). */
internal object PercentCoding {
    private const val SAFE = "-._~"

    fun encode(text: String): String = buildString {
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (code < 128 && (char.isLetterOrDigit() || char in SAFE)) {
                append(char)
            } else {
                append('%').append(code.toString(16).uppercase().padStart(2, '0'))
            }
        }
    }

    fun decode(text: String): String {
        val out = ByteArrayOutputStream()
        var index = 0
        while (index < text.length) {
            if (text[index] == '%') {
                require(index + 2 < text.length) { "Ongeldige codering: $text" }
                out.write(text.substring(index + 1, index + 3).toInt(16))
                index += 3
            } else {
                val end = text.indexOf('%', index).let { if (it < 0) text.length else it }
                out.write(text.substring(index, end).toByteArray(Charsets.UTF_8))
                index = end
            }
        }
        return out.toString("UTF-8")
    }
}
