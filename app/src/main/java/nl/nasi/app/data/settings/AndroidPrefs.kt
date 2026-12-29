package nl.nasi.app.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** De SharedPreferences met de naam [name]. */
class AndroidPrefs(context: Context, name: String) : Prefs {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String, default: String?): String? = prefs.getString(key, default)
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    override val all: Map<String, Any?> get() = prefs.all

    override fun edit(commit: Boolean, block: PrefsEditor.() -> Unit) =
        prefs.edit(commit = commit) { Editor(this).block() }

    private class Editor(private val to: SharedPreferences.Editor) : PrefsEditor {
        override fun putString(key: String, value: String) { to.putString(key, value) }
        override fun putBoolean(key: String, value: Boolean) { to.putBoolean(key, value) }
        override fun putInt(key: String, value: Int) { to.putInt(key, value) }
        override fun remove(key: String) { to.remove(key) }
        override fun clear() { to.clear() }
    }
}
