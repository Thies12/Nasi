package nl.nasi.tv.net

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val ALIAS = "nasi_tv_phones"
private const val PROVIDER = "AndroidKeyStore"
private const val IV = 12

/** De gekoppelde telefoons. Hun sleutels staan versleuteld met een sleutel uit de Android Keystore. */
class TvKeys(context: Context) {
    private val prefs = context.getSharedPreferences("phones", Context.MODE_PRIVATE)

    /** Willekeurig nummer waaraan de telefoon deze tv herkent. */
    val installId: String = prefs.getString("id", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("id", it).apply() }

    fun keyOf(phoneId: String): ByteArray? = runCatching {
        val data = Base64.decode(prefs.getString("key_$phoneId", null) ?: return null, Base64.NO_WRAP)
        cipher(Cipher.DECRYPT_MODE, data.copyOf(IV)).doFinal(data, IV, data.size - IV)
    }.getOrNull()

    fun save(phoneId: String, key: ByteArray) {
        val cipher = cipher(Cipher.ENCRYPT_MODE, null)
        val data = cipher.iv + cipher.doFinal(key)
        prefs.edit().putString("key_$phoneId", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
    }

    private fun cipher(mode: Int, iv: ByteArray?) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        if (iv == null) init(mode, secret()) else init(mode, secret(), GCMParameterSpec(128, iv))
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }
}
