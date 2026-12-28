package nl.nasi.link

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

private const val PHONE = "telefoon-0001"

class LinkTest {
    private val loopback = InetAddress.getLoopbackAddress()
    private val server = ServerSocket(0, 8, loopback)
    private val keys = HashMap<String, ByteArray>()
    private var time = 0L
    private val gate = PairingGate({ time }, { "123456" })
    private val shown = LinkedBlockingQueue<String>()
    private val tv = TvHandshake("tv-id", gate, { keys[it] }, { id, _, key -> keys[id] = key }, { shown += it ?: "" })

    @After
    fun close() = server.close()

    private fun serve(): CompletableFuture<TvHandshake.Accepted> {
        val result = CompletableFuture<TvHandshake.Accepted>()
        thread {
            try {
                result.complete(tv.accept(server.accept()))
            } catch (error: Throwable) {
                result.completeExceptionally(error)
            }
        }
        return result
    }

    private fun connect() = Socket(loopback, server.localPort)

    private fun phone(version: Int = Link.VERSION) = PhoneHandshake(PHONE, "Proeftelefoon", version)

    private fun pair(): Pair<PhoneHandshake.Paired, TvHandshake.Accepted> {
        val accepted = serve()
        val paired = phone().startPairing(connect()).tryCode("123456")
        return paired to accepted.get(5, TimeUnit.SECONDS)
    }

    private fun reasonOf(block: () -> Unit): LinkException.Reason {
        try {
            block()
        } catch (error: LinkException) {
            return error.reason
        }
        fail("verwachtte een fout")
        error("")
    }

    @Test
    fun pairingGivesBothSidesTheSameKeyAndAWorkingChannel() {
        val (paired, accepted) = pair()
        assertArrayEquals(paired.key, keys[PHONE])
        assertEquals("tv-id", paired.tvId)
        assertEquals("123456", shown.poll())
        assertEquals("", shown.poll(2, TimeUnit.SECONDS))
        paired.channel.write(LinkMessage.Seek(42))
        assertEquals(LinkMessage.Seek(42), accepted.channel.read())
        accepted.channel.write(LinkMessage.Closed("klaar"))
        assertEquals(LinkMessage.Closed("klaar"), paired.channel.read())
    }

    @Test
    fun wrongCodeCanBeRetriedOnTheSameConnection() {
        val accepted = serve()
        val pairing = phone().startPairing(connect())
        assertEquals(LinkException.Reason.WRONG_CODE, reasonOf { pairing.tryCode("000000") })
        assertNull(keys[PHONE])
        pairing.tryCode("123456")
        assertNotNull(accepted.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun fiveWrongCodesEndTheAttempt() {
        val accepted = serve()
        val pairing = phone().startPairing(connect())
        repeat(Link.CODE_TRIES - 1) {
            assertEquals(LinkException.Reason.WRONG_CODE, reasonOf { pairing.tryCode("000000") })
        }
        assertEquals(LinkException.Reason.TOO_MANY, reasonOf { pairing.tryCode("000000") })
        reasonOf { pairing.tryCode("123456") }
        assertTrue(runCatching { accepted.get(5, TimeUnit.SECONDS) }.isFailure)
        assertNull(keys[PHONE])
    }

    @Test
    fun expiredCodeIsRefused() {
        serve()
        val pairing = phone().startPairing(connect())
        time += Link.CODE_VALID_MS
        assertEquals(LinkException.Reason.EXPIRED, reasonOf { pairing.tryCode("123456") })
        assertNull(keys[PHONE])
    }

    @Test
    fun onlyOnePairingAtATimeAndNotOverAndOver() {
        assertTrue(gate.open() is PairingGate.Opened.Code)
        assertEquals(PairingGate.Opened.Busy, gate.open())
        gate.close()
        assertEquals(PairingGate.Opened.Wait, gate.open())
        repeat(4) {
            time += 11_000
            assertTrue(gate.open() is PairingGate.Opened.Code)
            gate.close()
        }
        time += 11_000
        assertEquals(PairingGate.Opened.Wait, gate.open())
        time += 10 * 60_000
        assertTrue(gate.open() is PairingGate.Opened.Code)
    }

    @Test
    fun secondPhoneGetsBusyWhileACodeIsShown() {
        serve()
        phone().startPairing(connect())
        serve()
        assertEquals(LinkException.Reason.BUSY, reasonOf { phone().startPairing(connect()) })
    }

    @Test
    fun knownPhoneReconnects() {
        val (paired, _) = pair()
        val accepted = serve()
        val channel = phone().resume(connect(), paired.key)
        val tvSide = accepted.get(5, TimeUnit.SECONDS)
        assertEquals(PHONE, tvSide.phoneId)
        channel.write(LinkMessage.Next)
        assertEquals(LinkMessage.Next, tvSide.channel.read())
    }

    @Test
    fun unknownPhoneAndWrongKeyAreRefused() {
        serve()
        assertEquals(LinkException.Reason.UNKNOWN_KEY, reasonOf { phone().resume(connect(), ByteArray(32)) })
        keys[PHONE] = ByteArray(32) { 1 }
        val accepted = serve()
        assertEquals(LinkException.Reason.REFUSED, reasonOf { phone().resume(connect(), ByteArray(32)) })
        assertTrue(runCatching { accepted.get(5, TimeUnit.SECONDS) }.isFailure)
    }

    @Test
    fun versionMismatchGivesAClearMessage() {
        serve()
        val reason = reasonOf { phone(Link.VERSION + 1).startPairing(connect()) }
        assertEquals(LinkException.Reason.VERSION, reason)
        assertTrue(reason.text.contains("bij"))
        assertTrue(shown.isEmpty())
    }

    @Test
    fun tamperedAndReplayedFramesAreRejected() {
        val key = ByteArray(32) { 7 }
        val sender = Sealer(key)
        val receiver = Sealer(key)
        val first = sender.seal("een".toByteArray())
        val second = sender.seal("twee".toByteArray())
        assertEquals("een", String(receiver.open(first)))
        assertEquals(LinkException.Reason.REFUSED, reasonOf { receiver.open(first) })
        val changed = second.clone().also { it[0] = (it[0] + 1).toByte() }
        assertEquals(LinkException.Reason.REFUSED, reasonOf { receiver.open(changed) })
        assertEquals("twee", String(receiver.open(second)))
        // Overslaan mag ook niet.
        sender.seal("drie".toByteArray())
        assertEquals(LinkException.Reason.REFUSED, reasonOf { receiver.open(sender.seal("vier".toByteArray())) })
    }

    @Test
    fun rawBytesOnAnOpenChannelCloseTheSession() {
        val accepted = serve()
        val socket = connect()
        phone().startPairing(socket).tryCode("123456")
        val session = LinkSession(accepted.get(5, TimeUnit.SECONDS).channel)
        val closed = CountDownLatch(1)
        session.start({ }, { closed.countDown() })
        writeFrame(socket.getOutputStream(), ByteArray(40))
        assertTrue(closed.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun oversizedFramesAreRefused() {
        val out = ByteArrayOutputStream()
        writeFrame(out, ByteArray(100))
        assertEquals(LinkException.Reason.PROTOCOL, reasonOf { readFrame(ByteArrayInputStream(out.toByteArray()), 99) })
        val huge = byteArrayOf(0x7f, -1, -1, -1)
        assertEquals(LinkException.Reason.PROTOCOL, reasonOf { readFrame(ByteArrayInputStream(huge), Link.MAX_FRAME) })
    }

    @Test
    fun oversizedHelloClosesTheConnection() {
        val accepted = serve()
        val socket = connect()
        socket.getOutputStream().write(byteArrayOf(0, 8, 0, 0))
        assertTrue(runCatching { accepted.get(5, TimeUnit.SECONDS) }.isFailure)
        // Dicht: einde of een fout.
        val end = try {
            socket.getInputStream().read()
        } catch (_: IOException) {
            -1
        }
        assertEquals(-1, end)
    }

    @Test
    fun sessionsExchangeMessagesAndPingsStayHidden() {
        val (paired, accepted) = pair()
        val phoneSide = LinkSession(paired.channel, pingMs = 20)
        val tvSide = LinkSession(accepted.channel, pingMs = 20)
        val atTv = LinkedBlockingQueue<LinkMessage>()
        val gone = CountDownLatch(1)
        phoneSide.start({ }, { })
        tvSide.start({ atTv += it }, { gone.countDown() })
        Thread.sleep(100)
        phoneSide.send(LinkMessage.Play)
        assertEquals(LinkMessage.Play, atTv.poll(5, TimeUnit.SECONDS))
        phoneSide.close(LinkMessage.Stop)
        assertEquals(LinkMessage.Stop, atTv.poll(5, TimeUnit.SECONDS))
        assertTrue(gone.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun unknownFieldsAndTypesAreHarmless() {
        val seek = decodeMessage("""{"t":"seek","positionMs":5,"nieuw":true}""".toByteArray())
        assertEquals(LinkMessage.Seek(5), seek)
        assertNull(decodeMessage("""{"t":"iets-nieuws"}""".toByteArray()))
    }

    @Test
    fun longQueueIsCutAroundTheChosenSong() {
        val items = List(500) { Item("http://10.0.0.1/$it" + "x".repeat(2000), "audio/mpeg", "lied $it") }
        val (load, from) = fitLoad(LinkMessage.Load(1, MediaKind.MUSIC, items, index = 400))
        assertTrue(encodeMessage(load).size < Link.MAX_FRAME)
        assertEquals(items[400], load.items[load.index])
        assertEquals(items[from], load.items[0])
    }
}
