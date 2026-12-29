package nl.nasi.app.data.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHashTest {
    @Test fun rightPinMatchesAndOtherDoesNot() {
        val stored = PinHash.make("1234")
        assertTrue(PinHash.matches("1234", stored))
        assertFalse(PinHash.matches("1235", stored))
        assertFalse(stored.contains("1234:"))
    }

    @Test fun samePinGetsDifferentSalt() {
        assertNotEquals(PinHash.make("1234"), PinHash.make("1234"))
    }

    @Test fun malformedNeverMatches() {
        for (stored in listOf("", "abc", "1:2", "x:AAAA:AAAA", "0:AAAA:AAAA", "1000::AAAA", "1000:!!:AAAA", "1000:AAAA:AAAA:AAAA")) {
            assertFalse(stored, PinHash.matches("1234", stored))
        }
    }
}
