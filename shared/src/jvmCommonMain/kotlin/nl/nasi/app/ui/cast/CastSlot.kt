package nl.nasi.app.ui.cast

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import nl.nasi.app.ui.common.LocalPlatform

/** De knop om te casten, als het apparaat dat kan. */
@Composable
fun CastButton(tint: Color = Color.Unspecified, speakers: Boolean = true) =
    LocalPlatform.current.CastButton(tint, speakers)
