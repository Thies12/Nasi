package nl.nasi.app.ui

import nl.nasi.app.ui.wizard.WizardStep
import nl.nasi.app.ui.wizard.WizardStep.DONE
import nl.nasi.app.ui.wizard.WizardStep.NOTIFICATIONS
import nl.nasi.app.ui.wizard.WizardStep.PIN
import nl.nasi.app.ui.wizard.WizardStep.SHARES
import nl.nasi.app.ui.wizard.reachableStep
import org.junit.Assert.assertEquals
import org.junit.Test

class WizardStepsTest {
    private val phone: (WizardStep) -> Boolean = { true }
    private val desktop: (WizardStep) -> Boolean = { it != NOTIFICATIONS && it != PIN }

    @Test
    fun `op de telefoon komt elke stap, heen en terug`() {
        assertEquals(NOTIFICATIONS, reachableStep(NOTIFICATIONS, SHARES, phone))
        assertEquals(PIN, reachableStep(PIN, NOTIFICATIONS, phone))
        assertEquals(DONE, reachableStep(DONE, PIN, phone))
        assertEquals(PIN, reachableStep(PIN, DONE, phone))
        assertEquals(NOTIFICATIONS, reachableStep(NOTIFICATIONS, PIN, phone))
    }

    @Test
    fun `op Windows gaan meldingen en pincode over, heen en terug`() {
        assertEquals(DONE, reachableStep(NOTIFICATIONS, SHARES, desktop))
        assertEquals(DONE, reachableStep(PIN, NOTIFICATIONS, desktop))
        assertEquals(SHARES, reachableStep(PIN, DONE, desktop))
    }
}
