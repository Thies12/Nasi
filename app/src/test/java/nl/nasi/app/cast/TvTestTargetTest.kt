package nl.nasi.app.cast

import nl.nasi.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvTestTargetTest {
    @Test
    fun hostAndPort() {
        assertEquals("10.0.2.2" to 47800, parseHostPort("10.0.2.2:47800"))
        assertNull(parseHostPort(""))
        assertNull(parseHostPort("10.0.2.2"))
        assertNull(parseHostPort(":5"))
        assertNull(parseHostPort("host:99999"))
    }

    /** Ook met -Pnasi.tvTest bouwen houdt de uitgaveversie dit leeg (draai testReleaseUnitTest). */
    @Test
    fun releaseHasNoTestTarget() {
        if (BuildConfig.DEBUG) return
        assertEquals("", BuildConfig.TV_TEST)
        assertEquals("", BuildConfig.TV_SERVE)
        assertEquals("", BuildConfig.SONOS_TEST)
    }
}
