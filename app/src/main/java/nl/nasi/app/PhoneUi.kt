package nl.nasi.app

import androidx.compose.ui.Modifier
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.LocalNetwork
import nl.nasi.app.ui.backup.PhoneBackupReviewCard
import nl.nasi.app.ui.cast.PhoneCastButton
import nl.nasi.app.ui.common.PlatformUi
import nl.nasi.app.ui.update.PhoneUpdateBanner
import nl.nasi.app.ui.wizard.PhoneNotificationsStep
import nl.nasi.app.ui.wizard.PhonePinStep
import nl.nasi.app.ui.wizard.WizardViewModel

private const val VPN_PACKAGE = "com.tailscale.ipn"

/** Alles wat alleen de telefoon kan: casten, bijwerken, fotoback-up, uploaden en meldingen. */
object PhoneUi : PlatformUi {
    @Composable
    override fun CastButton(tint: Color, speakers: Boolean) = PhoneCastButton(tint, speakers)

    @Composable
    override fun UpdateBanner() = PhoneUpdateBanner()

    @Composable
    override fun BackupReviewCard() = PhoneBackupReviewCard()

    @Composable
    override fun PhotoOnTv(photo: NasEntry) {
        val cast = LocalApp.current.cast
        val casting by cast.state.collectAsStateWithLifecycle()
        LaunchedEffect(casting.connected, photo) { if (casting.connected) cast.showPhoto(photo) }
    }

    @Composable
    override fun rememberUpload(folder: NasPath?, started: () -> Unit): (() -> Unit)? {
        val transfers = LocalApp.current.transferManager
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (folder != null && uris.isNotEmpty()) {
                transfers.enqueueUploads(uris, folder)
                started()
            }
        }
        return { pick.launch(arrayOf("*/*")) }
    }

    @Composable
    override fun uploadDrop(folder: NasPath, started: () -> Unit): Modifier = Modifier

    @Composable
    override fun rememberSubnet(): () -> String? {
        val context = LocalContext.current
        return { LocalNetwork.subnetPrefix(context) }
    }

    @Composable
    override fun VpnButton() {
        val context = LocalContext.current
        TextButton(onClick = { openVpnApp(context) }) { Text("Tailscale openen") }
    }

    @Composable
    override fun NotificationsStep(scope: ColumnScope, model: WizardViewModel) =
        with(scope) { PhoneNotificationsStep(model) }

    @Composable
    override fun PinStep(scope: ColumnScope, model: WizardViewModel) = PhonePinStep(model)

    private fun openVpnApp(context: Context) {
        val app = context.packageManager.getLaunchIntentForPackage(VPN_PACKAGE)
        val store = Intent(Intent.ACTION_VIEW, "market://details?id=$VPN_PACKAGE".toUri())
        val web = Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$VPN_PACKAGE".toUri())
        for (intent in listOfNotNull(app, store, web)) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Volgende mogelijkheid proberen.
            }
        }
    }
}
