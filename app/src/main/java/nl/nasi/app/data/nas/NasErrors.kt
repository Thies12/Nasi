package nl.nasi.app.data.nas

import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.protocol.transport.TransportException
import com.hierynomus.smbj.common.SMBRuntimeException
import nl.nasi.app.data.nas.NasException.Reason
import java.io.EOFException
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeoutException

/** Vertaalt fouten van smbj en het netwerk naar [NasException]. */
object NasErrors {
    const val STATUS_NAME_COLLISION = 0xC0000035L

    private val BY_STATUS: Map<Long, Reason> = buildMap {
        // inloggen
        listOf(0xC000006DL, 0xC000006EL, 0xC000006FL, 0xC0000070L, 0xC0000071L, 0xC0000072L, 0xC000015BL, 0xC0000193L, 0xC0000224L, 0xC0000234L)
            .forEach { put(it, Reason.WRONG_LOGIN) }
        // toegang
        listOf(0xC0000022L, 0xC00000CAL, 0xC0000061L, 0xC00000A2L, 0xC0000121L).forEach { put(it, Reason.NO_ACCESS) }
        // niet gevonden
        listOf(0xC000000FL, 0xC0000034L, 0xC000003AL, 0xC0000056L, 0xC0000103L).forEach { put(it, Reason.NOT_FOUND) }
        put(0xC00000CCL, Reason.SHARE_MISSING)
        listOf(0xC000007FL, 0xC0000044L).forEach { put(it, Reason.NO_SPACE) }
        // sessie of verbinding weg
        listOf(0xC00000C9L, 0xC0000203L, 0xC000035CL, 0xC000020CL, 0xC000020DL, 0xC0000128L)
            .forEach { put(it, Reason.INTERRUPTED) }
    }

    /**
     * [connecting] is waar tijdens het opzetten van de verbinding: netwerkfouten betekenen dan
     * "niet bereikbaar", daarna "verbinding weggevallen".
     */
    fun map(error: Throwable, connecting: Boolean = false): NasException {
        if (error is CancellationException) throw error
        val causes = generateSequence(error) { it.cause }.take(20).toList()
        causes.filterIsInstance<NasException>().firstOrNull()?.let { return it }
        causes.filterIsInstance<SMBApiException>().firstOrNull()?.let { return fromStatus(it, error) }
        if (causes.any { isNetworkError(it) } || error is SMBRuntimeException) {
            val reason = if (connecting) Reason.UNREACHABLE else Reason.INTERRUPTED
            return NasException(reason, cause = error)
        }
        return NasException(Reason.OTHER, cause = error)
    }

    fun statusCode(error: Throwable): Long? = generateSequence(error) { it.cause }.take(20)
        .filterIsInstance<SMBApiException>().firstOrNull()?.statusCode

    private fun fromStatus(api: SMBApiException, error: Throwable): NasException {
        val reason = BY_STATUS[api.statusCode and 0xFFFFFFFFL] ?: Reason.OTHER
        return NasException(reason, cause = error)
    }

    private fun isNetworkError(error: Throwable): Boolean =
        error is UnknownHostException || error is ConnectException || error is NoRouteToHostException ||
            error is SocketTimeoutException || error is SocketException || error is TransportException ||
            error is TimeoutException || error is EOFException ||
            (error is IOException && error.message?.contains("Broken pipe") == true)
}
