package nl.nasi.app.ui.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Ovale schakelaar: links je eigen map, rechts de gezamenlijke. */
@Composable
fun ShareSwitch(shared: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    OvalSwitch(
        SwitchHalf("Mijn map", Icons.Rounded.Person),
        SwitchHalf("Gezamenlijk", Icons.Rounded.Groups),
        shared,
        onChange,
        modifier,
    )
}
