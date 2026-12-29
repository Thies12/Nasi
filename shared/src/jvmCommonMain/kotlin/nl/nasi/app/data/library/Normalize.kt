package nl.nasi.app.data.library

import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")

/** Kleine letters, zonder accenten, leestekens als spaties: "Café-de_Nuit" wordt "cafe de nuit". */
fun normalize(text: String): String {
    val ascii = text.all { it.code < 128 }
    val plain = if (ascii) text else MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")
    val result = StringBuilder(plain.length)
    for (char in plain) {
        if (char.isLetterOrDigit()) {
            result.append(char.lowercaseChar())
        } else if (char != '\'' && char != '’' && result.isNotEmpty() && result.last() != ' ') {
            result.append(' ')
        }
    }
    return result.toString().trimEnd()
}
