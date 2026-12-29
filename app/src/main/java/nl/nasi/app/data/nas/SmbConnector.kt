package nl.nasi.app.data.nas

import com.hierynomus.mssmb2.SMB2Dialect
import com.hierynomus.protocol.commons.socket.ProxySocketFactory
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Eén ingelogde verbinding met de NAS en de geopende shares. */
internal class SmbLink private constructor(
    private val client: SMBClient,
    private val connection: Connection,
    val session: Session,
) {
    private val shares = HashMap<String, DiskShare>()

    val isAlive: Boolean get() = connection.isConnected

    /** De vaste identiteit die de NAS bij het verbinden noemt; null als hij er geen heeft (alles nul). */
    val serverId: String?
        get() = connection.connectionContext.serverGuid
            ?.takeIf { it.mostSignificantBits != 0L || it.leastSignificantBits != 0L }
            ?.toString()

    @Synchronized
    fun share(name: String): DiskShare = shares.getOrPut(name.lowercase()) {
        val share = session.connectShare(name)
        share as? DiskShare ?: throw NasException(NasException.Reason.SHARE_MISSING)
    }

    /** Sluit hard: bij een kapotte verbinding mag dit niet blijven hangen. */
    fun drop() {
        runCatching { connection.close(true) }
        runCatching { client.close() }
    }

    fun logout() {
        if (isAlive) runCatching { session.close() }
        drop()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val IO_TIMEOUT_S = 30L

        private fun config(): SmbConfig = SmbConfig.builder()
            .withDialects(
                SMB2Dialect.SMB_3_1_1, SMB2Dialect.SMB_3_0_2, SMB2Dialect.SMB_3_0,
                SMB2Dialect.SMB_2_1, SMB2Dialect.SMB_2_0_2,
            )
            .withSocketFactory(ProxySocketFactory(Proxy.NO_PROXY, CONNECT_TIMEOUT_MS))
            .withTimeout(IO_TIMEOUT_S, TimeUnit.SECONDS)
            // Ondertekenen is verplicht; versleutelen zodra de NAS het kan. SMB1 kent smbj niet.
            .withSigningRequired(true)
            .withEncryptData(true)
            .build()

        fun open(account: NasAccount): SmbLink {
            if (account.user.isBlank() || account.password.isEmpty()) {
                throw NasException(NasException.Reason.WRONG_LOGIN)
            }
            val client = SMBClient(config())
            try {
                val connection = client.connect(account.host, account.port)
                val login = AuthenticationContext(account.user, account.password.toCharArray(), "")
                val session = connection.authenticate(login)
                // Nooit stilletjes als gast verder als de login niet klopt.
                if (session.isGuest || session.isAnonymous) throw NasException(NasException.Reason.WRONG_LOGIN)
                return SmbLink(client, connection, session)
            } catch (error: Throwable) {
                runCatching { client.close() }
                throw NasErrors.map(error, connecting = true)
            }
        }
    }
}
