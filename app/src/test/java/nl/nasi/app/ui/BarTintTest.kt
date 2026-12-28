package nl.nasi.app.ui

import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.tintAt
import nl.nasi.app.ui.theme.tintIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarTintTest {
    @Test fun everyTintComesBackAsItWasStored() {
        Retro.tints.forEach { tint -> assertEquals(tint, tintAt(tintIndex(tint)!!)) }
    }

    @Test fun invalidValuesMeanNoColour() {
        assertNull(tintAt(-1))
        assertNull(tintAt(Retro.tints.size))
        assertNull(tintIndex(Retro.tints.first().copy(base = Retro.Cream)))
    }
}
