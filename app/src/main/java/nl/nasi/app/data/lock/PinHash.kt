package nl.nasi.app.data.lock

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Bewaart een pincode als PBKDF2-hash met eigen zout: "rondes:zout:hash". */
object PinHash {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    fun make(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val encoder = Base64.getEncoder()
        return "$ITERATIONS:${encoder.encodeToString(salt)}:${encoder.encodeToString(derive(pin, salt, ITERATIONS))}"
    }

    /** Onleesbare opslag past bij geen enkele pincode. */
    fun matches(pin: String, stored: String): Boolean = runCatching {
        val (iterations, salt, hash) = stored.split(":").also { require(it.size == 3) }
        val decoder = Base64.getDecoder()
        MessageDigest.isEqual(derive(pin, decoder.decode(salt), iterations.toInt()), decoder.decode(hash))
    }.getOrDefault(false)

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    }
}
