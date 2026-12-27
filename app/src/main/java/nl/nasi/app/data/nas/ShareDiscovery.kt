package nl.nasi.app.data.nas

import com.rapid7.client.dcerpc.mssrvs.ServerService
import com.rapid7.client.dcerpc.transport.SMBTransportFactories

/** Een gedeelde map op de NAS en of deze persoon erin mag kijken. */
data class NasShare(val name: String, val accessible: Boolean)

/** Vraagt de NAS welke gedeelde mappen er zijn (SRVSVC). */
internal class ShareDiscovery(private val session: SmbSessionHolder) {

    fun find(): List<NasShare>? {
        val names = try {
            session.onSession { ServerService(SMBTransportFactories.SRVSVC.getTransport(it)).shares1 }
                .filter { (it.type and TYPE_MASK) == DISK && !it.netName.endsWith("$") }
                .map { it.netName }
        } catch (error: NasException) {
            // Niet bereikbaar is een echte fout; weigeren of niet ondersteunen niet.
            if (error.reason == NasException.Reason.UNREACHABLE) throw error
            return null
        }
        return names.sortedWith(NaturalOrder).map { NasShare(it, canOpen(it)) }
    }

    private fun canOpen(name: String): Boolean =
        runCatching { session.retrying(name) { it.list("") } }.isSuccess

    private companion object {
        const val TYPE_MASK = 0xFFFF
        const val DISK = 0
    }
}
