package nl.nasi.app.data.transfer

import nl.nasi.app.data.nas.NasException.Reason
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyTest {
    @Test fun retriesLostConnectionsAFewTimes() {
        assertTrue(shouldRetry(Reason.INTERRUPTED, 1))
        assertTrue(shouldRetry(Reason.UNREACHABLE, 3))
        assertFalse(shouldRetry(Reason.INTERRUPTED, 4))
        assertFalse(shouldRetry(Reason.NO_ACCESS, 1))
        assertFalse(shouldRetry(Reason.NO_SPACE, 1))
    }
}
