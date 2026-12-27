package nl.nasi.app.data.nas

import java.io.IOException

/** Elke fout van de NAS, met een korte Nederlandse uitleg in [message]. */
class NasException(
    val reason: Reason,
    message: String = reason.text,
    cause: Throwable? = null,
) : IOException(message, cause) {

    enum class Reason(val text: String) {
        UNREACHABLE("De NAS is niet bereikbaar. Controleer de wifi, of zet buitenshuis je VPN aan (bijvoorbeeld Tailscale)."),
        WRONG_LOGIN("Gebruikersnaam of wachtwoord klopt niet."),
        NO_ACCESS("Je hebt hier geen toestemming voor."),
        NOT_FOUND("Dit bestand of deze map bestaat niet meer."),
        SHARE_MISSING("Deze gedeelde map bestaat niet op de NAS."),
        NO_SPACE("Er is niet genoeg ruimte."),
        INTERRUPTED("De verbinding met de NAS viel weg."),
        OTHER("Er ging iets mis."),
    }
}
