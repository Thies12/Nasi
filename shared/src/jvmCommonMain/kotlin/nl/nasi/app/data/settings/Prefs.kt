package nl.nasi.app.data.settings

/**
 * Kleine bewaarde instellingen. Op Android zijn dit de SharedPreferences (zelfde bestanden en sleutels als
 * altijd), op Windows een bestandje in de map van Nasi.
 */
interface Prefs {
    fun getString(key: String, default: String?): String?
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getInt(key: String, default: Int): Int
    val all: Map<String, Any?>

    /** Met [commit] pas terug als het op schijf staat. */
    fun edit(commit: Boolean = false, block: PrefsEditor.() -> Unit)
}

interface PrefsEditor {
    fun putString(key: String, value: String)
    fun putBoolean(key: String, value: Boolean)
    fun putInt(key: String, value: Int)
    fun remove(key: String)
    fun clear()
}

/** Versleutelt het wachtwoord met een sleutel van het apparaat zelf. */
interface PasswordBox {
    fun encrypt(text: String): String

    /** Gooit een fout als de sleutel weg is of de gegevens niet kloppen. */
    fun decrypt(encoded: String): String
}
