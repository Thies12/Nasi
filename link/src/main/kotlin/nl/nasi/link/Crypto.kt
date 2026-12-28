package nl.nasi.link

import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal const val KEY_BYTES = 32
internal val random = SecureRandom()

internal fun randomBytes(count: Int) = ByteArray(count).also(random::nextBytes)

internal fun ByteArray.base64(): String = Base64.getEncoder().encodeToString(this)

internal fun String.unbase64(): ByteArray =
    runCatching { Base64.getDecoder().decode(this) }.getOrElse { throw LinkException(LinkException.Reason.PROTOCOL) }

/** Een wegwerpsleutelpaar (P-256) voor één verbinding. */
internal class Ephemeral {
    private val pair: KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    val public: ByteArray get() = pair.public.encoded

    /** Het gedeelde geheim met de publieke sleutel van de ander. */
    fun agree(other: ByteArray): ByteArray = runCatching {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(other)) as ECPublicKey
        require(key.params.order == (pair.public as ECPublicKey).params.order)
        KeyAgreement.getInstance("ECDH").run {
            init(pair.private)
            doPhase(key, true)
            generateSecret()
        }
    }.getOrElse { throw LinkException(LinkException.Reason.PROTOCOL) }
}

/** Elk deel met zijn lengte ervoor, zodat delen niet in elkaar kunnen schuiven. */
internal fun joined(vararg parts: ByteArray): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    for (part in parts) {
        val size = part.size
        out.write(byteArrayOf((size ushr 24).toByte(), (size ushr 16).toByte(), (size ushr 8).toByte(), size.toByte()))
        out.write(part)
    }
    return out.toByteArray()
}

internal fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

internal fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
    init(SecretKeySpec(key, "HmacSHA256"))
    doFinal(data)
}

/** HKDF (RFC 5869) voor precies één blok van 32 bytes. */
internal fun hkdf(secret: ByteArray, salt: ByteArray, info: String): ByteArray =
    hmac(hmac(salt, secret), info.toByteArray() + 1.toByte())

internal fun sameBytes(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

/**
 * AES-256-GCM voor één richting. De teller is de nonce en reist niet mee: een herhaald, verwisseld of
 * veranderd bericht komt daardoor niet door de controle.
 */
internal class Sealer(key: ByteArray) {
    private val key = SecretKeySpec(key, "AES")
    private var counter = 0L

    fun seal(plain: ByteArray): ByteArray = run(Cipher.ENCRYPT_MODE, plain)

    fun open(sealed: ByteArray): ByteArray =
        runCatching { run(Cipher.DECRYPT_MODE, sealed) }.getOrElse { throw LinkException(LinkException.Reason.REFUSED) }

    private fun run(mode: Int, data: ByteArray): ByteArray {
        val nonce = ByteArray(12)
        for (i in 0 until 8) nonce[11 - i] = (counter ushr (8 * i)).toByte()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(mode, key, GCMParameterSpec(128, nonce))
        val result = cipher.doFinal(data)
        counter++
        return result
    }
}
