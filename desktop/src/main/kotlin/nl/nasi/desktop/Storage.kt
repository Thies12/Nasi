package nl.nasi.desktop

import com.sun.jna.platform.win32.Crypt32Util
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import nl.nasi.app.data.index.writeAtomically
import nl.nasi.app.data.settings.PasswordBox
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.data.settings.PrefsEditor
import java.io.File
import java.util.Base64

/** Instellingen als klein JSON-bestand. */
class FilePrefs(private val file: File) : Prefs {
    private var values: Map<String, JsonElement> = runCatching {
        Json.parseToJsonElement(file.readText()) as JsonObject
    }.getOrDefault(JsonObject(emptyMap()))

    private fun value(key: String) = synchronized(this) { values[key] as? JsonPrimitive }

    override fun getString(key: String, default: String?): String? =
        value(key)?.takeIf { it.isString }?.content ?: default

    override fun getBoolean(key: String, default: Boolean): Boolean = value(key)?.booleanOrNull ?: default
    override fun getInt(key: String, default: Int): Int = value(key)?.intOrNull ?: default

    override val all: Map<String, Any?>
        get() = synchronized(this) { values.mapValues { (key, _) -> getString(key, null) ?: value(key)?.content } }

    /** Schrijft altijd meteen; het zijn maar een paar regels. */
    override fun edit(commit: Boolean, block: PrefsEditor.() -> Unit) = synchronized(this) {
        val changed = LinkedHashMap(values)
        Editor(changed).block()
        values = changed
        file.parentFile.mkdirs()
        writeAtomically(file, JsonObject(changed).toString())
    }

    private class Editor(private val to: MutableMap<String, JsonElement>) : PrefsEditor {
        override fun putString(key: String, value: String) { to[key] = JsonPrimitive(value) }
        override fun putBoolean(key: String, value: Boolean) { to[key] = JsonPrimitive(value) }
        override fun putInt(key: String, value: Int) { to[key] = JsonPrimitive(value) }
        override fun remove(key: String) { to.remove(key) }
        override fun clear() { to.clear() }
    }
}

/** Versleuteld met Windows (DPAPI): alleen te lezen door dezelfde Windows-gebruiker op deze computer. */
class WindowsPasswordBox : PasswordBox {
    override fun encrypt(text: String): String =
        Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(text.toByteArray(Charsets.UTF_8)))

    override fun decrypt(encoded: String): String =
        String(Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(encoded)), Charsets.UTF_8)
}
