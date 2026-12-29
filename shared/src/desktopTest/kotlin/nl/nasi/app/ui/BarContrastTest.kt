package nl.nasi.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import nl.nasi.app.ui.shell.Tab
import nl.nasi.app.ui.theme.LINE_CONTRAST
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.TEXT_CONTRAST
import nl.nasi.app.ui.theme.contrast
import nl.nasi.app.ui.theme.dimmed
import nl.nasi.app.ui.theme.readable
import org.junit.Assert.assertTrue
import org.junit.Test

class BarContrastTest {
    /** Achtergrond en tekst van de gewone balk: licht en donker. */
    private val plain = listOf(Retro.Cream to Retro.Ink, Color(0xFF0B1E2F) to Retro.Cream)

    private fun checkLabel(text: Color, background: Color) {
        assertTrue(contrast(text, background) >= TEXT_CONTRAST)
        val soft = dimmed(text, background).compositeOver(background)
        assertTrue(contrast(soft, background) >= TEXT_CONTRAST)
    }

    @Test fun dimmedLabelsStayReadableOnEveryBar() {
        plain.forEach { (background, text) -> checkLabel(text, background) }
        Retro.tints.forEach { checkLabel(it.on, it.base) }
    }

    @Test fun theLineStandsOutOnEveryBar() {
        plain.forEach { (background, text) ->
            Tab.entries.forEach {
                assertTrue(contrast(readable(it.tint.base, background, text, LINE_CONTRAST), background) >= LINE_CONTRAST)
            }
        }
        Retro.tints.forEach {
            assertTrue(contrast(readable(it.second, it.base, it.on, LINE_CONTRAST), it.base) >= LINE_CONTRAST)
        }
    }
}
