package nl.nasi.app.data.settings

import android.content.Context
import androidx.core.content.edit
import nl.nasi.app.data.nas.NasAccount

/** Bewaart wie er ingelogd is. */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)
    private val cipher by lazy { PasswordCipher() }

    /** Geeft null als niemand ingelogd is, ook als de sleutel van het wachtwoord kwijt is. */
    fun load(): NasAccount? {
        val host = prefs.getString("host", null) ?: return null
        return runCatching {
            NasAccount(
                host = host,
                port = prefs.getInt("port", NasAccount.DEFAULT_PORT),
                user = prefs.getString("user", null)!!,
                password = cipher.decrypt(prefs.getString("password", null)!!),
                personalShare = prefs.getString("personalShare", null)!!,
                sharedShare = prefs.getString("sharedShare", "")!!,
            )
        }.getOrElse {
            clear()
            null
        }
    }

    fun save(account: NasAccount) {
        val password = cipher.encrypt(account.password)
        prefs.edit(commit = true) {
            putString("host", account.host)
            putInt("port", account.port)
            putString("user", account.user)
            putString("password", password)
            putString("personalShare", account.personalShare)
            putString("sharedShare", account.sharedShare)
        }
    }

    fun clear() = prefs.edit(commit = true) { clear() }
}
