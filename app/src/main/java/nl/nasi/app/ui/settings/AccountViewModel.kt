package nl.nasi.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.isReadOnly

data class AccountForm(
    val address: String = "",
    val password: String = "",
    val sharedShare: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
)

/** Adres, wachtwoord en gezamenlijke map wijzigen; pas bewaren als het werkt. */
class AccountViewModel(private val container: AppContainer) : ViewModel() {
    private val old = container.account.value
    private val mutable = MutableStateFlow(
        AccountForm(address = old?.let(::addressOf).orEmpty(), sharedShare = old?.sharedShare.orEmpty()),
    )
    val state: StateFlow<AccountForm> = mutable.asStateFlow()

    private fun addressOf(account: NasAccount): String {
        val host = if (':' in account.host) "[${account.host}]" else account.host
        return if (account.port == NasAccount.DEFAULT_PORT) host else "$host:${account.port}"
    }

    fun edit(transform: (AccountForm) -> AccountForm) {
        mutable.value = transform(mutable.value).copy(error = null, saved = false)
    }

    fun save() {
        val current = old ?: return
        val form = mutable.value
        viewModelScope.launch {
            mutable.value = form.copy(busy = true, error = null)
            try {
                val target = NasAccount.parseHost(form.address)
                val account = current.copy(
                    host = target.host,
                    port = target.port,
                    password = form.password.ifEmpty { current.password },
                    sharedShare = form.sharedShare.trim(),
                )
                withContext(Dispatchers.IO) { checkShared(account) }
                container.signIn(account)
                mutable.value = form.copy(busy = false, saved = true)
            } catch (error: NasException) {
                mutable.value = form.copy(busy = false, error = error.message)
            } catch (error: IllegalArgumentException) {
                mutable.value = form.copy(busy = false, error = error.message)
            }
        }
    }

    private fun checkShared(account: NasAccount) {
        if (account.sharedShare.isEmpty()) return
        NasClient(account, account.isReadOnly()).use { it.checkShare(account.sharedShare) }
    }
}
