package nl.nasi.link

import java.io.Closeable
import java.net.Socket

/** Versleutelde berichten over een aangemelde verbinding. Lezen en schrijven elk vanaf één draad. */
class SecureChannel internal constructor(
    private val socket: Socket,
    private val out: Sealer,
    private val incoming: Sealer,
) : Closeable {
    val remoteAddress get() = socket.inetAddress

    fun write(message: LinkMessage) {
        val plain = encodeMessage(message)
        if (plain.size > Link.MAX_FRAME - 16) throw LinkException(LinkException.Reason.PROTOCOL)
        writeFrame(socket.getOutputStream(), out.seal(plain))
    }

    /** Null bij een soort bericht dat deze versie niet kent. */
    fun read(): LinkMessage? = decodeMessage(incoming.open(readFrame(socket.getInputStream(), Link.MAX_FRAME)))

    override fun close() {
        runCatching { socket.close() }
    }
}
