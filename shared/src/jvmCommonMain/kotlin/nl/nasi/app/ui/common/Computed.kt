package nl.nasi.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Computed(val keys: List<Any?>, val value: Any?)

/** Bewaart uitkomsten zolang het scherm in de terugstapel staat, zodat terugkomen meteen iets toont. */
class ComputedCache : ViewModel() {
    internal val values = HashMap<String, Any>()
}

/**
 * Rekent [compute] uit buiten de main thread. Zolang de nieuwe uitkomst er niet is blijft de vorige in beeld;
 * null alleen de allereerste keer. Verouderd werk wordt afgebroken.
 */
@Suppress("UNCHECKED_CAST")
@Composable
fun <T : Any> computed(name: String, vararg keys: Any?, compute: () -> T): T? {
    val cache = viewModel { ComputedCache() }
    val wanted = keys.toList()
    var result by remember(name) { mutableStateOf(cache.values[name] as Computed?) }
    val latest by rememberUpdatedState(compute)
    LaunchedEffect(name, wanted) {
        if (result?.keys != wanted) {
            val value = withContext(Dispatchers.Default) { latest() }
            result = Computed(wanted, value)
            cache.values[name] = result!!
        }
    }
    return result?.value as T?
}
