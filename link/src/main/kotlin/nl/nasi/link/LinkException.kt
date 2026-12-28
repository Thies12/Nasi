package nl.nasi.link

import java.io.IOException

/** Waarom verbinden of koppelen niet lukte, met een tekst die zo getoond kan worden. */
class LinkException(val reason: Reason) : IOException(reason.text) {
    enum class Reason(val text: String) {
        UNREACHABLE("De tv is niet bereikbaar. Staan beide op dezelfde wifi?"),
        VERSION("De versies passen niet. Werk Nasi op de telefoon en op de tv bij."),
        UNKNOWN_KEY("De tv kent deze telefoon niet meer. Koppel opnieuw."),
        BUSY("De tv is met een andere telefoon aan het koppelen. Probeer het zo nog eens."),
        WAIT("Even wachten en dan opnieuw proberen."),
        WRONG_CODE("Die code klopt niet. Kijk op de tv en probeer opnieuw."),
        TOO_MANY("Te vaak een verkeerde code. Probeer opnieuw voor een nieuwe code."),
        EXPIRED("De code is verlopen. Probeer opnieuw voor een nieuwe code."),
        REFUSED("De controle mislukte. Probeer opnieuw."),
        PROTOCOL("De tv gaf een onbegrijpelijk antwoord."),
    }
}
