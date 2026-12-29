package nl.nasi.app.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.wizard.WizardViewModel

/** De stukjes scherm die per apparaat anders zijn. Wat een apparaat niet kan, tekent daar niets. */
interface PlatformUi {
    @Composable
    fun CastButton(tint: Color, speakers: Boolean)

    @Composable
    fun UpdateBanner()

    @Composable
    fun BackupReviewCard()

    /** Zet de foto die in beeld is ook op de tv. */
    @Composable
    fun PhotoOnTv(photo: NasEntry)

    /** Kiest bestanden om naar [folder] te zetten; null als dat hier niet kan. */
    @Composable
    fun rememberUpload(folder: NasPath?, started: () -> Unit): (() -> Unit)?

    /** Bestanden op deze map slepen om ze te uploaden; waar dat niet kan doet dit niets. */
    @Composable
    fun uploadDrop(folder: NasPath, started: () -> Unit): Modifier

    /** Het thuisnetwerk, bijvoorbeeld "192.168.1". */
    @Composable
    fun rememberSubnet(): () -> String?

    /** De knop naar de VPN-app, in de instelhulp. */
    @Composable
    fun VpnButton()

    @Composable
    fun NotificationsStep(scope: ColumnScope, model: WizardViewModel)

    @Composable
    fun PinStep(scope: ColumnScope, model: WizardViewModel)
}

val LocalPlatform = staticCompositionLocalOf<PlatformUi> { error("Geen PlatformUi") }

@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Verbergt de balken van het systeem zolang [hidden] waar is; bij het weggaan komen ze terug. */
@Composable
expect fun SystemBars(hidden: Boolean)

/** Niet als iemand animaties op het apparaat heeft uitgezet. */
@Composable
expect fun motionAllowed(): Boolean
