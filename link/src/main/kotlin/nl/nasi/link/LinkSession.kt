package nl.nasi.link

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

private const val QUEUE = 64
private const val FLUSH_MS = 2_000L

/**
 * Een lopende verbinding: versturen wacht nooit, stilte wordt met pings gevuld en een ander die weg is wordt
 * binnen ongeveer 15 seconden opgemerkt. [onClosed] komt precies één keer, behalve na zelf [close].
 */
class LinkSession(
    private val channel: SecureChannel,
    private val pingMs: Long = Link.PING_MS,
) {
    private class Out(val message: LinkMessage?)

    private val outgoing = LinkedBlockingQueue<Out>(QUEUE)
    private val done = AtomicBoolean()

    @Volatile
    private var onClosed: () -> Unit = {}

    val remoteAddress get() = channel.remoteAddress

    fun start(onMessage: (LinkMessage) -> Unit, onClosed: () -> Unit) {
        this.onClosed = onClosed
        thread(isDaemon = true, name = "link-read") { read(onMessage) }
        thread(isDaemon = true, name = "link-write") { write() }
    }

    fun send(message: LinkMessage) {
        if (!done.get() && !outgoing.offer(Out(message))) fail()
    }

    /** Zelf stoppen; [last] gaat er nog uit. */
    fun close(last: LinkMessage? = null) {
        if (!done.compareAndSet(false, true)) return
        if (last != null) outgoing.offer(Out(last))
        if (!outgoing.offer(Out(null))) channel.close()
        // Hangt het schrijven, dan toch dicht.
        thread(isDaemon = true, name = "link-close") {
            Thread.sleep(FLUSH_MS)
            channel.close()
        }
    }

    private fun fail() {
        if (!done.compareAndSet(false, true)) return
        channel.close()
        outgoing.clear()
        outgoing.offer(Out(null))
        onClosed()
    }

    private fun read(onMessage: (LinkMessage) -> Unit) {
        try {
            while (!done.get()) {
                val message = channel.read() ?: continue
                if (message != LinkMessage.Ping && !done.get()) onMessage(message)
            }
        } catch (_: Exception) {
            fail()
        }
    }

    private fun write() {
        try {
            while (true) {
                val next = outgoing.poll(pingMs, TimeUnit.MILLISECONDS)
                if (next == null) {
                    channel.write(LinkMessage.Ping)
                    continue
                }
                channel.write(next.message ?: break)
            }
            channel.close()
        } catch (_: Exception) {
            fail()
        }
    }
}
