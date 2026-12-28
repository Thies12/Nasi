package nl.nasi.link

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/*
 * Aanmelden. Beide kanten sturen een wegwerpsleutel (ECDH P-256) en een willekeurig getal.
 *
 * Koppelen (eerste keer): de tv toont een code van zes cijfers. Elke kant bewijst met een HMAC over het
 * ECDH-geheim, het hele gesprek en de code dat hij die code kent, met een eigen rol in de invoer. De tv
 * controleert eerst de telefoon en bewijst zich daarna pas. Uit het gesprek volgt een sleutel van 32 bytes die
 * beide bewaren.
 *
 * Bekend: beide bewijzen dat ze die sleutel hebben, met verse getallen en wegwerpsleutels (later uitlekken
 * van de sleutel maakt oude gesprekken niet leesbaar). Daarna is elk bericht versleuteld en gecontroleerd.
 *
 * Niet gedekt: iemand die tijdens het koppelen actief tussen telefoon en tv zit op het thuisnetwerk (zich
 * voordoet als tv) kan de code uit het bewijs van de telefoon afleiden. Daarvoor zou een PAKE nodig zijn.
 */

@Serializable
internal data class Hello(
    val version: Int,
    val pairing: Boolean,
    val phoneId: String,
    val phoneName: String,
    val key: String,
    val nonce: String,
)

@Serializable
internal data class HelloReply(
    val version: Int,
    val tvId: String = "",
    val key: String = "",
    val nonce: String = "",
    val error: String? = null,
)

@Serializable
internal data class Proof(val mac: String)

@Serializable
internal data class Result(val mac: String = "", val error: String? = null)

private val json = Json { ignoreUnknownKeys = true }

private const val ROLE_PHONE = "nasi-phone"
private const val ROLE_TV = "nasi-tv"

private val watchdog = Executors.newSingleThreadScheduledExecutor { task ->
    Thread(task, "link-watchdog").apply { isDaemon = true }
}

/** Sluit de verbinding als [block] niet binnen de tijd klaar is, ook als de ander druppelsgewijs stuurt. */
internal fun <T> Socket.within(ms: Long, block: () -> T): T {
    val kill = watchdog.schedule({ runCatching { close() } }, ms, TimeUnit.MILLISECONDS)
    try {
        return block()
    } finally {
        kill.cancel(false)
    }
}

private inline fun <reified T> Socket.send(value: T): ByteArray =
    json.encodeToString(value).toByteArray().also { writeFrame(getOutputStream(), it) }

private inline fun <reified T> Socket.receive(): Pair<T, ByteArray> {
    val bytes = readFrame(getInputStream(), Link.MAX_HELLO)
    val value = runCatching { json.decodeFromString<T>(String(bytes)) }
        .getOrElse { throw LinkException(LinkException.Reason.PROTOCOL) }
    return value to bytes
}

private fun errorOf(name: String) =
    LinkException(LinkException.Reason.entries.firstOrNull { it.name == name } ?: LinkException.Reason.PROTOCOL)

/** Het gedeelde geheim en de vingerafdruk van het gesprek tot nu toe. */
private class Talk(val shared: ByteArray, val transcript: ByteArray) {
    fun pairKey() = hkdf(shared, transcript, "nasi pair")
    fun longTermKey() = hkdf(shared, transcript, "nasi long term")
    fun authKey(longTerm: ByteArray) = hkdf(joined(shared, longTerm), transcript, "nasi auth")

    fun proof(key: ByteArray, role: String, code: String = ""): ByteArray =
        hmac(key, joined(role.toByteArray(), transcript, code.toByteArray()))

    fun channel(socket: Socket, longTerm: ByteArray, phone: Boolean): SecureChannel {
        val secret = joined(shared, longTerm)
        val up = Sealer(hkdf(secret, transcript, "nasi phone to tv"))
        val down = Sealer(hkdf(secret, transcript, "nasi tv to phone"))
        return SecureChannel(socket, if (phone) up else down, if (phone) down else up)
    }
}

/** De telefoonkant. */
class PhoneHandshake(
    private val phoneId: String,
    private val phoneName: String,
    private val version: Int = Link.VERSION,
) {
    class Paired(val tvId: String, val key: ByteArray, val channel: SecureChannel)

    /** Een lopende koppeling: de tv toont nu een code. */
    inner class Pairing internal constructor(private val socket: Socket, val tvId: String, private val talk: Any) {
        fun tryCode(code: String): Paired {
            val talk = talk as Talk
            return guarded(socket, Link.HANDSHAKE_MS) {
                val pairKey = talk.pairKey()
                socket.send(Proof(talk.proof(pairKey, ROLE_PHONE, code).base64()))
                val result = socket.receive<Result>().first
                result.error?.let { throw errorOf(it) }
                if (!sameBytes(result.mac.unbase64(), talk.proof(pairKey, ROLE_TV, code))) {
                    throw LinkException(LinkException.Reason.REFUSED)
                }
                val key = talk.longTermKey()
                socket.soTimeout = Link.DEAD_MS
                Paired(tvId, key, talk.channel(socket, key, phone = true))
            }
        }

        fun cancel() {
            runCatching { socket.close() }
        }
    }

    private fun hello(socket: Socket, pairing: Boolean): Pair<HelloReply, Talk> {
        socket.soTimeout = Link.HANDSHAKE_MS.toInt()
        val mine = Ephemeral()
        val sent = socket.send(
            Hello(version, pairing, phoneId, phoneName.take(60), mine.public.base64(), randomBytes(KEY_BYTES).base64()),
        )
        val (reply, received) = socket.receive<HelloReply>()
        reply.error?.let { throw errorOf(it) }
        if (reply.version != version) throw LinkException(LinkException.Reason.VERSION)
        return reply to Talk(mine.agree(reply.key.unbase64()), sha256(joined(sent, received)))
    }

    /** Vraagt de tv een code te tonen. Op deze verbinding kan daarna een paar keer geprobeerd worden. */
    fun startPairing(socket: Socket): Pairing = guarded(socket, Link.HANDSHAKE_MS) {
        val (reply, talk) = hello(socket, pairing = true)
        // De gebruiker typt nu; dat mag zo lang als de code geldig is.
        socket.soTimeout = Link.CODE_VALID_MS.toInt()
        Pairing(socket, reply.tvId, talk)
    }

    fun resume(socket: Socket, key: ByteArray): SecureChannel = guarded(socket, Link.HANDSHAKE_MS) {
        val (_, talk) = hello(socket, pairing = false)
        val auth = talk.authKey(key)
        socket.send(Proof(talk.proof(auth, ROLE_PHONE).base64()))
        val result = socket.receive<Result>().first
        result.error?.let { throw errorOf(it) }
        if (!sameBytes(result.mac.unbase64(), talk.proof(auth, ROLE_TV))) {
            throw LinkException(LinkException.Reason.REFUSED)
        }
        socket.soTimeout = Link.DEAD_MS
        talk.channel(socket, key, phone = true)
    }

    /** Bij een fout gaat de verbinding dicht, behalve na een verkeerde code: dan mag het nog eens. */
    private fun <T> guarded(socket: Socket, ms: Long, block: () -> T): T = try {
        socket.within(ms, block)
    } catch (error: IOException) {
        val known = error as? LinkException
        if (known?.reason != LinkException.Reason.WRONG_CODE) runCatching { socket.close() }
        throw known ?: LinkException(LinkException.Reason.UNREACHABLE)
    }
}

/** De tvkant. */
class TvHandshake(
    private val tvId: String,
    private val gate: PairingGate,
    private val keyOf: (phoneId: String) -> ByteArray?,
    private val save: (phoneId: String, phoneName: String, key: ByteArray) -> Unit,
    /** De code om te tonen, of null als hij weg mag. */
    private val showCode: (String?) -> Unit,
) {
    class Accepted(val phoneId: String, val phoneName: String, val channel: SecureChannel)

    /** Gooit (en sluit de verbinding) als de telefoon niet door de controle komt. */
    fun accept(socket: Socket): Accepted = try {
        socket.soTimeout = Link.HANDSHAKE_MS.toInt()
        val (hello, received) = socket.within(Link.HANDSHAKE_MS) { socket.receive<Hello>() }
        if (hello.version != Link.VERSION) refuseHello(socket, LinkException.Reason.VERSION)
        if (hello.phoneId.length !in 8..64 || hello.nonce.unbase64().size != KEY_BYTES) {
            throw LinkException(LinkException.Reason.PROTOCOL)
        }
        if (hello.pairing) pair(socket, hello, received) else resume(socket, hello, received)
    } catch (error: Exception) {
        runCatching { socket.close() }
        throw error as? LinkException ?: LinkException(LinkException.Reason.UNREACHABLE)
    }

    private fun refuseHello(socket: Socket, reason: LinkException.Reason): Nothing {
        socket.send(HelloReply(Link.VERSION, error = reason.name))
        throw LinkException(reason)
    }

    private fun reply(socket: Socket, hello: Hello, received: ByteArray): Talk {
        val mine = Ephemeral()
        val shared = mine.agree(hello.key.unbase64())
        val sent = socket.send(
            HelloReply(Link.VERSION, tvId, mine.public.base64(), randomBytes(KEY_BYTES).base64()),
        )
        return Talk(shared, sha256(joined(received, sent)))
    }

    private fun resume(socket: Socket, hello: Hello, received: ByteArray): Accepted {
        val key = keyOf(hello.phoneId) ?: refuseHello(socket, LinkException.Reason.UNKNOWN_KEY)
        return socket.within(Link.HANDSHAKE_MS) {
            val talk = reply(socket, hello, received)
            val auth = talk.authKey(key)
            val proof = socket.receive<Proof>().first
            if (!sameBytes(proof.mac.unbase64(), talk.proof(auth, ROLE_PHONE))) {
                socket.send(Result(error = LinkException.Reason.REFUSED.name))
                throw LinkException(LinkException.Reason.REFUSED)
            }
            socket.send(Result(talk.proof(auth, ROLE_TV).base64()))
            accepted(socket, hello, talk, key)
        }
    }

    private fun pair(socket: Socket, hello: Hello, received: ByteArray): Accepted {
        val code = when (val opened = gate.open()) {
            is PairingGate.Opened.Code -> opened.code
            PairingGate.Opened.Busy -> refuseHello(socket, LinkException.Reason.BUSY)
            PairingGate.Opened.Wait -> refuseHello(socket, LinkException.Reason.WAIT)
        }
        try {
            showCode(code)
            val talk = reply(socket, hello, received)
            socket.soTimeout = Link.CODE_VALID_MS.toInt()
            return socket.within(Link.CODE_VALID_MS) { awaitCode(socket, hello, talk) }
        } finally {
            gate.close()
            showCode(null)
        }
    }

    private fun awaitCode(socket: Socket, hello: Hello, talk: Talk): Accepted {
        val pairKey = talk.pairKey()
        while (true) {
            val mac = socket.receive<Proof>().first.mac.unbase64()
            var right = ""
            val verdict = gate.check { code ->
                right = code
                sameBytes(mac, talk.proof(pairKey, ROLE_PHONE, code))
            }
            if (verdict == PairingGate.Verdict.OK) {
                val key = talk.longTermKey()
                save(hello.phoneId, hello.phoneName.take(60), key)
                socket.send(Result(talk.proof(pairKey, ROLE_TV, right).base64()))
                return accepted(socket, hello, talk, key)
            }
            val reason = when (verdict) {
                PairingGate.Verdict.WRONG -> LinkException.Reason.WRONG_CODE
                PairingGate.Verdict.TOO_MANY -> LinkException.Reason.TOO_MANY
                else -> LinkException.Reason.EXPIRED
            }
            socket.send(Result(error = reason.name))
            if (verdict != PairingGate.Verdict.WRONG) throw LinkException(reason)
        }
    }

    private fun accepted(socket: Socket, hello: Hello, talk: Talk, key: ByteArray): Accepted {
        socket.soTimeout = Link.DEAD_MS
        return Accepted(hello.phoneId, hello.phoneName.take(60), talk.channel(socket, key, phone = false))
    }
}
