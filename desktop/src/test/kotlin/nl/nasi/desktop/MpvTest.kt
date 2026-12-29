package nl.nasi.desktop

import com.sun.jna.Memory
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasPath
import nl.nasi.desktop.video.FrameGrabber
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import nl.nasi.desktop.mpv.Mpv
import nl.nasi.desktop.mpv.MpvEvent
import nl.nasi.desktop.mpv.MpvHandle
import nl.nasi.desktop.mpv.NasStreams
import nl.nasi.desktop.mpv.Renderer
import nl.nasi.desktop.mpv.askMpv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** libmpv zelf, met de test-NAS (alleen lezen); overgeslagen als een van beide ontbreekt. */
class MpvTest {
    private fun nasUp() =
        runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", 1445), 500) } }.isSuccess

    private val account = NasAccount("127.0.0.1", 1445, "persoon1", "test-persoon1", sharedShare = "testshare")

    @Test
    fun isTheLgplBuild() {
        assumeTrue(Mpv.available)
        val report = askMpv()
        report.lines.forEach(::println)
        assertTrue(report.isLgpl)
    }

    /** Wacht tot het bestand geladen is of mislukt. */
    private fun outcome(events: LinkedBlockingQueue<MpvEvent>): MpvEvent? {
        val end = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < end) {
            val event = events.poll(1, TimeUnit.SECONDS) ?: continue
            if (event is MpvEvent.Loaded || event is MpvEvent.Ended) return event
        }
        return null
    }

    private fun play(client: NasClient, uri: String, action: (MpvHandle, MpvEvent?) -> Unit) {
        val events = LinkedBlockingQueue<MpvEvent>()
        MpvHandle(mapOf("vo" to "libmpv", "ao" to "null"), events = { events.add(it) }).use { mpv ->
            NasStreams({ client }).register(mpv)
            val renderer = Renderer(mpv)
            try {
                assertTrue(mpv.command("loadfile", uri))
                val event = outcome(events)
                if (event == MpvEvent.Loaded) assertTrue("geen beeld", (1..50).any { renderer.awaitFrame(100) })
                action(mpv, event)
                if (event == MpvEvent.Loaded) {
                    Memory(320L * 180 * 4).let { assertTrue(renderer.render(it, 320, 180, 320 * 4)) }
                }
            } finally {
                renderer.close()
            }
        }
    }

    @Test
    fun readsAVideoStraightFromTheNas() {
        assumeTrue(Mpv.available && nasUp())
        NasClient(account, true).use { nas ->
            play(nas, "nasi://personal_folder/Video's/Vakantiefilm.mp4") { mpv, event ->
                assertEquals(MpvEvent.Loaded, event)
                assertEquals(60.0, mpv.get("duration")!!.toDouble(), 1.0)
                assertTrue(mpv.command("seek", "40", "absolute"))
                Thread.sleep(1_000)
                assertTrue(mpv.get("time-pos")!!.toDouble() >= 39.0)
            }
        }
    }

    /** Een afspeellijst die zich als video voordoet mag niets van het net of de computer halen. */
    /** Het beeld wordt nog verkleind; een doorzichtige vierde byte zou dan een leeg plaatje geven. */
    @Test
    fun videoPicturesStayVisibleWhenScaled() {
        assumeTrue(Mpv.available && nasUp())
        NasClient(NasAccount("127.0.0.1", 1445, "persoon1", "test-persoon1", sharedShare = "testshare"), true).use { nas ->
            val entry = nas.stat(NasPath("personal_folder", "Video's/Vakantiefilm.mp4"))
            val image = checkNotNull(FrameGrabber { false }.grab(nas, entry, 320))
            val surface = Surface.makeRasterN32Premul(32, 18)
            surface.canvas.drawImageRect(image, Rect.makeWH(32f, 18f))
            val bitmap = Bitmap().apply { allocN32Pixels(32, 18) }
            assertTrue(surface.readPixels(bitmap, 0, 0))
            assertEquals(255, bitmap.getColor(16, 9) ushr 24)
        }
    }

    @Test
    fun aFileCannotPointElsewhere() {
        assumeTrue(Mpv.available && nasUp())
        val visits = AtomicInteger()
        ServerSocket(0).use { server ->
            thread(isDaemon = true) {
                runCatching { while (true) server.accept().also { visits.incrementAndGet() }.close() }
            }
            val url = "http://127.0.0.1:${server.localPort}/geheim.ts"
            val lists = listOf(
                "#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:10,\n$url\n#EXT-X-ENDLIST\n",
                "#EXTM3U\n$url\n",
                "ffconcat version 1.0\nfile '$url'\n",
                "[playlist]\nFile1=$url\n",
            )
            for (text in lists) {
                val file = File.createTempFile("nasi", ".mp4").apply { writeText(text) }
                val events = LinkedBlockingQueue<MpvEvent>()
                try {
                    MpvHandle(mapOf("vo" to "null", "ao" to "null"), events = { events.add(it) }).use { mpv ->
                        mpv.command("loadfile", file.path)
                        Thread.sleep(2_500)
                    }
                } finally {
                    file.delete()
                }
            }
        }
        assertEquals(0, visits.get())
    }
}
