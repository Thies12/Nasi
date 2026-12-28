package nl.nasi.link

/** Afspraken die telefoon en tv allebei kennen. */
object Link {
    const val SERVICE_TYPE = "_nasitv._tcp"
    const val VERSION = 1

    /** Vaste poort van de tv; is die bezet, dan een willekeurige (de telefoon hoort hem via NSD). */
    const val PREFERRED_PORT = 47800

    /** Grootste bericht na het aanmelden. */
    const val MAX_FRAME = 512 * 1024

    /** Grootste bericht zolang de ander nog niet bewezen heeft wie hij is. */
    const val MAX_HELLO = 4 * 1024

    const val PING_MS = 5_000L
    const val DEAD_MS = 15_000
    const val HANDSHAKE_MS = 10_000L
    const val CODE_VALID_MS = 120_000L
    const val CODE_TRIES = 5
    const val CODE_DIGITS = 6
}
