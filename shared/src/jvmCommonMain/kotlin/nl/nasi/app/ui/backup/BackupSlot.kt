package nl.nasi.app.ui.backup

import androidx.compose.runtime.Composable
import nl.nasi.app.ui.common.LocalPlatform

/** Verwijderde foto's bekijken, als het apparaat een fotoback-up heeft. */
@Composable
fun BackupReviewCard() = LocalPlatform.current.BackupReviewCard()
