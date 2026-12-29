package nl.nasi.desktop

import java.net.URI
import java.io.File
import java.awt.Frame
import java.awt.FileDialog
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.desktop.update.DesktopUpdateBanner
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.PlatformUi
import nl.nasi.app.ui.wizard.WizardStep
import nl.nasi.app.ui.wizard.WizardViewModel
import java.net.Inet4Address
import java.net.NetworkInterface

/** Casten, fotoback-up en meldingen zijn er op Windows niet: daar komt geen knop. */
object DesktopUi : PlatformUi {
    @Composable
    override fun CastButton(tint: Color, speakers: Boolean) = Unit

    @Composable
    override fun UpdateBanner() {
        val container = LocalContainer.current as DesktopContainer
        DesktopUpdateBanner(container.updates, container.quit)
    }

    @Composable
    override fun BackupReviewCard() = Unit

    @Composable
    override fun PhotoOnTv(photo: NasEntry) = Unit

    @Composable
    override fun rememberUpload(folder: NasPath?, started: () -> Unit): (() -> Unit)? {
        val container = LocalContainer.current as DesktopContainer
        val begin by rememberUpdatedState(started)
        return {
            val dialog = FileDialog(null as Frame?, "Uploaden", FileDialog.LOAD).apply {
                isMultipleMode = true
                isVisible = true
            }
            val files = dialog.files.orEmpty().filter { it.isFile }
            if (folder != null && files.isNotEmpty()) {
                container.transferManager.enqueueUploads(folder, files)
                begin()
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
    @Composable
    override fun uploadDrop(folder: NasPath, started: () -> Unit): Modifier {
        val container = LocalContainer.current as DesktopContainer
        val begin by rememberUpdatedState(started)
        val target = remember(folder) {
            object : DragAndDropTarget {
                override fun onDrop(event: DragAndDropEvent): Boolean {
                    val data = event.dragData() as? DragData.FilesList ?: return false
                    val files = data.readFiles().mapNotNull { runCatching { File(URI(it)) }.getOrNull() }
                        .filter { it.isFile }
                    if (files.isEmpty()) return false
                    container.transferManager.enqueueUploads(folder, files)
                    begin()
                    return true
                }
            }
        }
        return Modifier.dragAndDropTarget(
            shouldStartDragAndDrop = { it.dragData() is DragData.FilesList },
            target = target,
        )
    }

    @Composable
    override fun rememberSubnet(): () -> String? = ::subnet

    @Composable
    override fun VpnButton() = Unit

    /** Wordt overgeslagen; komt hij toch in beeld (na herstel), dan meteen door. */
    @Composable
    override fun NotificationsStep(scope: ColumnScope, model: WizardViewModel) {
        LaunchedEffect(Unit) { model.go(WizardStep.DONE) }
    }

    /** Geen pincode op Windows. */
    @Composable
    override fun PinStep(scope: ColumnScope, model: WizardViewModel) {
        LaunchedEffect(Unit) { model.go(WizardStep.DONE) }
    }

    /** Bijvoorbeeld "192.168.1"; virtuele netwerken en VPN's tellen niet. */
    private fun subnet(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual && !it.isPointToPoint }
            .filterNot { card -> VIRTUAL.containsMatchIn(card.displayName) }
            .flatMap { it.inetAddresses.asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress?.substringBeforeLast('.')
    }.getOrNull()

    private val VIRTUAL = Regex("(?i)virtual|hyper-v|vethernet|wsl|docker|vpn|tailscale|wireguard|tap-")
}
