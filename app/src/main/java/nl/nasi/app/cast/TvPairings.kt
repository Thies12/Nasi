package nl.nasi.app.cast

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.nasi.app.data.settings.PasswordCipher
import java.util.UUID

private const val PREFIX = "key_"

/**
 * De gekoppelde tv's. De sleutels staan versleuteld (Android Keystore) en gaan niet mee in een back-up. Ze
 * horen bij de telefoon en blijven dus staan na uitloggen.
 */
class TvPairings(context: Context) {
    private val prefs = context.getSharedPreferences("nasi_tv", Context.MODE_PRIVATE)
    private val cipher by lazy { PasswordCipher("nasi_tv") }
    private val current = MutableStateFlow(keys().size)
    val count: StateFlow<Int> = current.asStateFlow()

    /** Willekeurig nummer waaraan de tv deze telefoon herkent. */
    val phoneId: String
        get() = prefs.getString("phone", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("phone", it).apply() }

    fun has(tv: String): Boolean = prefs.contains(PREFIX + tv)

    fun keyOf(tv: String): ByteArray? = runCatching {
        Base64.decode(cipher.decrypt(prefs.getString(PREFIX + tv, null) ?: return null), Base64.NO_WRAP)
    }.getOrNull()

    fun save(tv: String, key: ByteArray) {
        prefs.edit().putString(PREFIX + tv, cipher.encrypt(Base64.encodeToString(key, Base64.NO_WRAP))).apply()
        current.value = keys().size
    }

    fun forgetAll() {
        prefs.edit().apply { keys().forEach { remove(PREFIX + it) } }.apply()
        current.value = 0
    }

    private fun keys() = prefs.all.keys.filter { it.startsWith(PREFIX) }.map { it.removePrefix(PREFIX) }
}
