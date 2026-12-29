package nl.nasi.app.ui.update

import androidx.compose.runtime.Composable
import nl.nasi.app.ui.common.LocalPlatform

/** "Nieuwe versie klaar", als het apparaat zichzelf bijwerkt. */
@Composable
fun UpdateBanner() = LocalPlatform.current.UpdateBanner()
