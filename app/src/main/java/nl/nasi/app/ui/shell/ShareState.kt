package nl.nasi.app.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalContainer

/** De hoofdmap die bij de schakelaar hoort; zonder gezamenlijke map altijd de eigen map. */
fun NasAccount.rootFor(shared: Boolean): NasPath = sharedRoot?.takeIf { shared } ?: personalRoot

fun NasAccount.shareFor(shared: Boolean): String = rootFor(shared).share

/** De gekozen share; null als niemand ingelogd is. */
@Composable
fun currentShare(): String? {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    return account?.shareFor(shared)
}
