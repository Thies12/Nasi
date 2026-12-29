package nl.nasi.app.ui.open

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
actual fun motionOn(): Boolean = true

// Windows heeft geen balken die met het scherm meekleuren.
@Composable
actual fun BarIcons(on: Color) = Unit

@Composable
actual fun NavIcons(on: Color) = Unit
