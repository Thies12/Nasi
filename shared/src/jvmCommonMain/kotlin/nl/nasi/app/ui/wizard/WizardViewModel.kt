package nl.nasi.app.ui.wizard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.Container
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasFinder
import nl.nasi.app.data.nas.NasShare
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

class WizardViewModel(
    private val container: Container,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(restore())
    val state: StateFlow<WizardState> = mutable.asStateFlow()
    private var client: NasClient? = null
    private var searchJob: Job? = null

    private fun restore(): WizardState {
        val step = WizardStep.entries[saved.get<Int>("step") ?: 0]
        val initial = WizardState(
            // Zonder wachtwoord kun je niet verder dan het inloggen.
            step = if (step > WizardStep.LOGIN) WizardStep.LOGIN else step,
            address = saved["address"] ?: "",
            user = saved["user"] ?: "",
        )
        return initial.copy(
            personalShare = saved["personal"] ?: initial.personalShare,
            sharedShare = saved["shared"] ?: "",
        )
    }

    private fun change(transform: (WizardState) -> WizardState) {
        mutable.update(transform)
        val now = mutable.value
        saved["step"] = now.step.ordinal
        saved["address"] = now.address
        saved["user"] = now.user
        saved["personal"] = now.personalShare
        saved["shared"] = now.sharedShare
    }

    fun go(step: WizardStep) =
        change { it.copy(step = reachableStep(step, it.step, ::asked), error = null, busy = false) }

    /** De stappen die dit apparaat laat zien. */
    val steps: List<WizardStep> get() = WizardStep.entries.filter(::asked)

    private fun asked(step: WizardStep): Boolean = when (step) {
        WizardStep.NOTIFICATIONS -> container.asksNotifications
        WizardStep.PIN -> container.asksPin
        else -> true
    }

    fun back() {
        val step = state.value.step
        if (step > WizardStep.WELCOME) go(WizardStep.entries[step.ordinal - 1])
    }

    fun setAddress(text: String) = change { it.copy(address = text, error = null, unreachable = false) }
    fun setUser(text: String) = change { it.copy(user = text, error = null) }
    fun setPassword(text: String) = change { it.copy(password = text, error = null) }
    fun setPersonalShare(text: String) = change { it.copy(personalShare = text, personalCheck = ShareCheck.Unknown) }
    fun setSharedShare(text: String) = change { it.copy(sharedShare = text, sharedCheck = ShareCheck.Unknown) }

    fun search(subnetPrefix: String?) {
        if (searchJob?.isActive == true) return
        if (subnetPrefix == null) {
            change { it.copy(error = "Dit apparaat zit niet op wifi. Vul het adres zelf in.") }
            return
        }
        searchJob = viewModelScope.launch {
            change { it.copy(searching = true, found = null, error = null) }
            val found = NasFinder.find(subnetPrefix)
            change { it.copy(searching = false, found = found) }
        }
    }

    /** Antwoordt er iets op dit adres? Dan door naar inloggen. */
    fun testAddress() {
        val target = try {
            NasAccount.parseHost(state.value.address)
        } catch (error: IllegalArgumentException) {
            change { it.copy(error = error.message) }
            return
        }
        viewModelScope.launch {
            change { it.copy(busy = true, error = null, unreachable = false) }
            val answers = withContext(Dispatchers.IO) {
                try {
                    Socket().use { it.connect(InetSocketAddress(target.host, target.port), 4000) }
                    true
                } catch (_: IOException) {
                    false
                }
            }
            if (answers) go(WizardStep.LOGIN) else change { it.copy(busy = false, unreachable = true) }
        }
    }

    fun login() {
        if (!state.value.canLogin) return
        viewModelScope.launch {
            change { it.copy(busy = true, error = null) }
            try {
                val shares = withContext(Dispatchers.IO) { connect() }
                change { it.withShares(shares).copy(busy = false, step = WizardStep.SHARES) }
                checkShares()
            } catch (error: NasException) {
                change { it.copy(busy = false, error = error.message) }
            }
        }
    }

    private fun connect(): List<NasShare>? {
        client?.close()
        val target = account()
        val fresh = NasClient(target, container.isReadOnly(target))
        client = fresh
        fresh.testLogin()
        return fresh.listShares()
    }

    private fun WizardState.withShares(found: List<NasShare>?): WizardState {
        if (found == null) return copy(shares = null)
        val open = found.filter { it.accessible }.map { it.name }
        val personal = personalShare.takeIf { it in open }
            ?: open.firstOrNull { it.equals("home", true) }
            ?: personalShare
        return copy(shares = found, personalShare = personal, sharedShare = sharedShare.takeIf { it in open } ?: "")
    }

    fun checkShares() {
        val nas = client ?: return
        val personal = state.value.personalShare.trim()
        val shared = state.value.sharedShare.trim()
        viewModelScope.launch {
            change {
                it.copy(
                    personalCheck = ShareCheck.Checking,
                    sharedCheck = if (shared.isEmpty()) ShareCheck.Unknown else ShareCheck.Checking,
                )
            }
            val personalResult = check(nas, personal)
            change { it.copy(personalCheck = personalResult) }
            if (shared.isNotEmpty()) {
                val sharedResult = check(nas, shared)
                change { it.copy(sharedCheck = sharedResult) }
            }
        }
    }

    private suspend fun check(nas: NasClient, share: String): ShareCheck = withContext(Dispatchers.IO) {
        if (share.isEmpty()) return@withContext ShareCheck.Failed("Vul een naam in.")
        try {
            nas.checkShare(share)
            ShareCheck.Ok
        } catch (error: NasException) {
            val advice = when (error.reason) {
                NasException.Reason.SHARE_MISSING -> "Controleer de naam bij Geavanceerd."
                NasException.Reason.NO_ACCESS -> "Vraag de beheerder van de NAS om toegang."
                else -> "Probeer het opnieuw."
            }
            ShareCheck.Failed("${error.message} $advice")
        }
    }

    /** Bewaart het account; de app gaat daarna vanzelf naar Start. */
    fun finish() {
        viewModelScope.launch {
            change { it.copy(busy = true, error = null) }
            try {
                container.signIn(account())
                saved.keys().toList().forEach { saved.remove<Any>(it) }
                client?.close()
                client = null
                mutable.value = WizardState()
            } catch (error: NasException) {
                change { it.copy(busy = false, error = error.message) }
            }
        }
    }

    private fun account(): NasAccount {
        val now = state.value
        val target = NasAccount.parseHost(now.address)
        return NasAccount(
            host = target.host,
            port = target.port,
            user = now.user.trim(),
            password = now.password,
            personalShare = now.personalShare.trim(),
            sharedShare = if (now.sharedCheck is ShareCheck.Failed) "" else now.sharedShare.trim(),
        )
    }

    override fun onCleared() {
        val old = client ?: return
        client = null
        // Afmelden praat met de NAS: niet op de main thread.
        Thread { old.close() }.start()
    }
}
