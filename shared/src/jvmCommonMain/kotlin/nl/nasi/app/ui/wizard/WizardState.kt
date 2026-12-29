package nl.nasi.app.ui.wizard

import nl.nasi.app.data.nas.NasShare

enum class WizardStep { WELCOME, FIND, LOGIN, SHARES, NOTIFICATIONS, PIN, DONE }

/**
 * Waar je uitkomt als je van [from] naar [target] gaat: stappen die niet [asked] worden gaan over, heen en
 * terug. De eerste en laatste stap moeten altijd gevraagd worden.
 */
internal fun reachableStep(target: WizardStep, from: WizardStep, asked: (WizardStep) -> Boolean): WizardStep {
    val direction = if (from > target) -1 else 1
    var step = target
    while (!asked(step)) step = WizardStep.entries[step.ordinal + direction]
    return step
}

sealed interface ShareCheck {
    data object Unknown : ShareCheck
    data object Checking : ShareCheck
    data object Ok : ShareCheck
    data class Failed(val message: String) : ShareCheck
}

data class WizardState(
    val step: WizardStep = WizardStep.WELCOME,
    val address: String = "",
    val user: String = "",
    /** Alleen in het geheugen: overleeft draaien, niet het afsluiten van de app. */
    val password: String = "",
    val personalShare: String = "personal_folder",
    val sharedShare: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val unreachable: Boolean = false,
    val searching: Boolean = false,
    val found: List<String>? = null,
    /** null als de NAS geen lijst van gedeelde mappen geeft. */
    val shares: List<NasShare>? = null,
    val personalCheck: ShareCheck = ShareCheck.Unknown,
    val sharedCheck: ShareCheck = ShareCheck.Unknown,
) {
    val canLogin: Boolean get() = user.isNotBlank() && password.isNotEmpty() && !busy
    val oneShareWorks: Boolean get() = personalCheck == ShareCheck.Ok || sharedCheck == ShareCheck.Ok
}
