package nl.nasi.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.setMain
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.MutableSharedFlow
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.ui.common.DesktopBack
import nl.nasi.app.ui.theme.ThemeMode
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import javax.imageio.ImageIO

/**
 * De echte schermen tegen de test-NAS, als plaatje bewaard. Draait alleen met -Pnasi.screens=<map>; er komt
 * geen venster en niets van het scherm van de computer in beeld.
 */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private val out = System.getProperty("nasi.screens")?.let(::File)

    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    @Composable
    private fun Hosted(container: DesktopContainer, search: MutableSharedFlow<Unit>) {
        val owner = androidx.compose.runtime.remember { Owner() }
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            NasiContent(container, windowsDark = false, search)
        }
    }

    @Test
    fun screens() {
        assumeTrue(out != null)
        assumeTrue(runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", 1445), 500) } }.isSuccess)
        out!!.mkdirs()
        // De klikken van de test komen niet van de Swing-thread, die de navigatie anders eist.
        Dispatchers.setMain(Dispatchers.Unconfined)
        val data = File(out, "data").apply { deleteRecursively(); mkdirs() }
        System.setProperty("nasi.data", data.path)
        val container = DesktopContainer()
        SingletonImageLoader.setSafe { container.images.loader }
        shots(container, "breed", 1280, 800, wizard = true)
        shots(container, "smal", 440, 860, wizard = false)
        container.signOutNow()
        Thread.sleep(2_000)
        data.deleteRecursively()
    }

    private fun shots(container: DesktopContainer, name: String, width: Int, height: Int, wizard: Boolean) =
        runDesktopComposeUiTest(width, height, testTimeout = 5.minutes) {
            val search = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
            setContent { Hosted(container, search) }
            if (wizard) wizard(container, name)
            for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
                container.uiPrefs.setThemeMode(mode)
                val theme = if (mode == ThemeMode.LIGHT) "licht" else "donker"
                for (tab in listOf("Muziek", "Film", "Foto's", "Bestanden")) {
                    tab(tab)
                    settle(2_500)
                    shot("$name-$theme-${tab.replace("'", "").lowercase()}")
                }
                if (mode == ThemeMode.LIGHT) {
                    tab("Film")
                    click("Gezamenlijk")
                    settle(2_500)
                    shot("$name-$theme-film-gezamenlijk")
                    val poster = hasContentDescription("De Blauwe Haven") and hasClickAction()
                    if (onAllNodes(poster).fetchSemanticsNodes().isNotEmpty()) {
                        onAllNodes(poster).onFirst().performMouseInput { rightClick() }
                        settle(800)
                        shot("$name-$theme-rechtsklik")
                        back()
                    } else println("Geen poster gevonden")
                    extras(container, search, "$name-$theme")
                    tab("Film")
                    click("Mijn map")
                }
            }
        }

    private fun SkikoComposeUiTest.wizard(container: DesktopContainer, name: String) {
        settle(500)
        shot("$name-start-welkom")
        click("Beginnen")
        waitFor(hasText("Adres van de NAS"))
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("127.0.0.1:1445")
        shot("$name-start-adres")
        click("Verbinding testen")
        waitFor(hasText("Gebruikersnaam"))
        onAllNodes(hasSetTextAction())[0].performTextInput("persoon1")
        onAllNodes(hasSetTextAction())[1].performTextInput("test-persoon1")
        shot("$name-start-inloggen")
        click("Inloggen")
        waitFor(hasText("Verder"))
        settle(1_500)
        shot("$name-start-mappen")
        click("testshare")
        settle(1_500)
        click("Verder")
        waitFor(hasText("Aan de slag"))
        click("Aan de slag")
        val end = System.currentTimeMillis() + 20_000
        while (container.account.value == null && System.currentTimeMillis() < end) settle(200)
        check(container.account.value != null) { "Inloggen lukte niet" }
        // Het overzicht en de miniaturen de tijd geven.
        settle(8_000)
    }

    private fun SkikoComposeUiTest.extras(container: DesktopContainer, search: MutableSharedFlow<Unit>, prefix: String) {
        search.tryEmit(Unit)
        settle(1_000)
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("kade")
        settle(4_000)
        shot("$prefix-zoeken")
        back()

        tab("Foto's")
        settle(2_000)
        val photo = SemanticsMatcher("foto") { node ->
            node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }
                .any { it.startsWith("Foto van") }
        } and hasClickAction()
        if (onAllNodes(photo).fetchSemanticsNodes().isNotEmpty()) {
            onAllNodes(photo).onFirst().performClick()
            settle(3_000)
            shot("$prefix-fotokijker")
            onAllNodes(isRoot()).onFirst().performMouseInput { scroll(-5f, androidx.compose.ui.test.ScrollWheel.Vertical) }
            settle(800)
            shot("$prefix-fotokijker-ingezoomd")
            back()
        } else {
            println("Geen foto gevonden om te openen")
        }

        tab("Film")
        settle(1_000)
        click("Banden")
        settle(2_000)
        shot("$prefix-bak")
        click("Posters")

        tab("Bestanden")
        settle(1_000)
        for (label in listOf("Mappen bekijken", "Alle mappen", "Mappen")) {
            if (onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isEmpty()) continue
            onAllNodes(hasText(label) and hasClickAction()).onLast().performClick()
            settle(2_000)
            shot("$prefix-mappen")
            break
        }
        click("Instellingen")
        settle(1_000)
        if (onAllNodes(hasText("Zoals Windows")).fetchSemanticsNodes().isNotEmpty()) shot("$prefix-instellingen")
        back()
    }

    /** Smal staat Instellingen in het uitschuifpaneel. */
    private fun SkikoComposeUiTest.click(text: String) {
        val wanted = hasText(text) and hasClickAction()
        if (onAllNodes(wanted).fetchSemanticsNodes().isEmpty()) {
            val menu = onAllNodes(hasContentDescription("Menu", substring = true, ignoreCase = true))
            if (menu.fetchSemanticsNodes().isNotEmpty()) {
                menu.onFirst().performClick()
                settle(800)
            }
        }
        if (onAllNodes(wanted).fetchSemanticsNodes().isEmpty()) {
            println("Niet gevonden: $text")
            return
        }
        onAllNodes(wanted).onFirst().performClick()
        settle(500)
    }

    private fun SkikoComposeUiTest.tab(name: String) {
        var tries = 0
        val wanted = hasText(name) and hasClickAction()
        while (onAllNodes(wanted).fetchSemanticsNodes().isEmpty() && tries++ < 4) back()
        click(name)
    }

    private fun ComposeUiTest.back() {
        runOnIdle { DesktopBack.handle() }
        settle(600)
    }

    private fun ComposeUiTest.settle(millis: Long) {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            Thread.sleep(50)
            // Wachttijden in de schermen lopen op de klok van de test.
            mainClock.advanceTimeBy(50)
            waitForIdle()
        }
    }

    private fun ComposeUiTest.waitFor(matcher: SemanticsMatcher) =
        waitUntil("wachten", 30_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun SkikoComposeUiTest.shot(name: String) {
        waitForIdle()
        val roots = onAllNodes(isRoot())
        ImageIO.write(roots.onFirst().captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }
}
