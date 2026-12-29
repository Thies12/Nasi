package nl.nasi.desktop.mpv

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Wat deze libmpv zelf over zijn versie en bouw zegt. */
data class MpvReport(val lines: List<String>) {
    /** Alleen de LGPL-bouw mag mee: nooit met GPL- of niet-vrije onderdelen. */
    val isLgpl: Boolean
        get() = lines.any { "-Dgpl=false" in it } &&
            lines.none { "--enable-gpl" in it || "--enable-nonfree" in it || "-Dgpl=true" in it }
}

/** Start mpv heel even en bewaart wat het bij het opstarten meldt (niveau v). Blokkeert kort. */
fun askMpv(): MpvReport {
    val lines = mutableListOf<String>()
    val configured = CountDownLatch(1)
    MpvHandle(mapOf("vo" to "null", "ao" to "null"), logLevel = "v", events = { event ->
        if (event is MpvEvent.Log) {
            synchronized(lines) { lines.add("[${event.prefix}] ${event.text}") }
            if ("FFmpeg" in event.text) configured.countDown()
        }
    }).use { mpv ->
        configured.await(2, TimeUnit.SECONDS)
        // De versieregels komen vlak na elkaar.
        Thread.sleep(150)
        val versions = listOf("mpv-version", "ffmpeg-version", "mpv-configuration")
            .mapNotNull { name -> mpv.get(name)?.let { "$name: $it" } }
        synchronized(lines) { lines.addAll(versions) }
    }
    return MpvReport(synchronized(lines) { lines.toList() })
}
