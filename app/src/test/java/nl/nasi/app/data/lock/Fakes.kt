package nl.nasi.app.data.lock

import nl.nasi.app.data.settings.PasswordBox
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.data.settings.PrefsEditor

/** Instellingen in het geheugen. */
class MemoryPrefs : Prefs {
    private val values = mutableMapOf<String, Any?>()

    override fun getString(key: String, default: String?) = values[key] as String? ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
    override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
    override val all: Map<String, Any?> get() = values

    override fun edit(commit: Boolean, block: PrefsEditor.() -> Unit) {
        object : PrefsEditor {
            override fun putString(key: String, value: String) { values[key] = value }
            override fun putBoolean(key: String, value: Boolean) { values[key] = value }
            override fun putInt(key: String, value: Int) { values[key] = value }
            override fun remove(key: String) { values.remove(key) }
            override fun clear() = values.clear()
        }.block()
    }
}

/** Nepsleutel; met [broken] is de sleutel kwijt. */
class FakeBox(var broken: Boolean = false) : PasswordBox {
    override fun encrypt(text: String) = "box:$text"

    override fun decrypt(encoded: String): String {
        check(!broken) { "Sleutel ontbreekt" }
        return encoded.removePrefix("box:")
    }
}
