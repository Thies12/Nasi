package nl.nasi.app.ui.wizard

import nl.nasi.app.data.nas.NasShare

enum class WizardStep { WELCOME, FIND, LOGIN, SHARES, NOTIFICATIONS, DONE }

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
