package nl.nasi.app.ui

import nl.nasi.app.ui.theme.TEXT_CONTRAST
import nl.nasi.app.ui.theme.contrast
import nl.nasi.app.ui.theme.darkColors
import nl.nasi.app.ui.theme.lightColors
import org.junit.Assert.assertTrue
import org.junit.Test

class SnackbarContrastTest {
    @Test fun textAndActionStayReadable() {
        listOf(lightColors, darkColors).forEach {
            assertTrue(contrast(it.inverseOnSurface, it.inverseSurface) >= TEXT_CONTRAST)
            assertTrue(contrast(it.inversePrimary, it.inverseSurface) >= TEXT_CONTRAST)
        }
    }
}
