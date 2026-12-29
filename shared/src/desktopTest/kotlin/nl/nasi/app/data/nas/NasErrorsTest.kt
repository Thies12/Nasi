package nl.nasi.app.data.nas

import com.hierynomus.mssmb2.SMB2MessageCommandCode
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.protocol.transport.TransportException
import com.hierynomus.smbj.common.SMBRuntimeException
import nl.nasi.app.data.nas.NasException.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeoutException

class NasErrorsTest {
    private fun status(code: Long) = SMBApiException(code, SMB2MessageCommandCode.SMB2_CREATE, null)

    @Test fun mapsStatusCodes() {
        val expected = mapOf(
            0xC000006DL to Reason.WRONG_LOGIN,
            0xC0000022L to Reason.NO_ACCESS,
            0xC0000034L to Reason.NOT_FOUND,
            0xC000003AL to Reason.NOT_FOUND,
            0xC00000CCL to Reason.SHARE_MISSING,
            0xC000007FL to Reason.NO_SPACE,
            0xC0000203L to Reason.INTERRUPTED,
            0xC0000001L to Reason.OTHER,
        )
        expected.forEach { (code, reason) -> assertEquals("$code", reason, NasErrors.map(status(code)).reason) }
    }

    @Test fun looksAtNestedCauses() {
        val error = RuntimeException(SMBRuntimeException(status(0xC0000022L)))
        assertEquals(Reason.NO_ACCESS, NasErrors.map(error).reason)
    }

    @Test fun networkErrorsDependOnThePhase() {
        val errors = listOf(
            ConnectException(), UnknownHostException(), SocketTimeoutException(),
            SMBRuntimeException(TransportException("weg")), RuntimeException(TimeoutException()),
            IOException(TransportException("weg")),
        )
        for (error in errors) {
            assertEquals(Reason.UNREACHABLE, NasErrors.map(error, connecting = true).reason)
            assertEquals(Reason.INTERRUPTED, NasErrors.map(error).reason)
        }
    }

    @Test fun keepsOwnExceptionsAndCancellation() {
        val own = NasException(Reason.NO_SPACE)
        assertSame(own, NasErrors.map(RuntimeException(own)))
        assertThrows(CancellationException::class.java) { NasErrors.map(CancellationException()) }
        assertEquals(Reason.OTHER, NasErrors.map(IllegalStateException()).reason)
    }

    @Test fun unreachableMentionsWifiAndTailscale() {
        val message = NasException(Reason.UNREACHABLE).message.orEmpty()
        assertTrue(message.contains("wifi") && message.contains("Tailscale"))
    }
}
