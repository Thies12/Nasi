package nl.nasi.app.data.lock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    private val prefs = MemoryPrefs()
    private val box = FakeBox()
    private var time = Moment(boot = 1, elapsed = 10_000)

    private fun lock() = AppLock(LockStore(prefs) { box }) { time }
    private fun pass(millis: Long) { time = time.copy(elapsed = time.elapsed + millis) }
    private fun reboot() { time = Moment(time.boot + 1, 500) }
    private fun fail(lock: AppLock, times: Int) = repeat(times) { lock.check("0000") }

    @Test fun withoutPinThereIsNoLock() {
        val lock = lock()
        assertEquals(LockState.NO_PIN, lock.state)
        assertEquals(0L, lock.openLeft())
    }

    @Test fun pinMustBeFourDigits() {
        for (pin in listOf("123", "12345", "12a4", "")) {
            assertThrows(IllegalArgumentException::class.java) { lock().setPin(pin) }
        }
        assertEquals(LockState.NO_PIN, lock().state)
    }

    @Test fun openForOneHourWithoutUse() {
        val lock = lock()
        lock.setPin("1234")
        assertEquals(LockState.OPEN, lock.state)
        pass(OPEN_MILLIS - 1)
        lock.refresh()
        assertEquals(LockState.OPEN, lock.state)
        assertEquals(1L, lock.openLeft())
        pass(1)
        lock.refresh()
        assertEquals(LockState.LOCKED, lock.state)
        assertEquals(0L, lock.openLeft())
    }

    @Test fun rebootLocks() {
        val lock = lock()
        lock.setPin("1234")
        reboot()
        lock.refresh()
        assertEquals(LockState.LOCKED, lock.state)
        assertEquals(LockState.LOCKED, lock().state)
    }

    @Test fun clockGoingBackwardsLocks() {
        assertEquals(0L, openLeft(Moment(1, 100), Moment(1, 99)))
        assertEquals(0L, openLeft(null, Moment(1, 99)))
    }

    @Test fun newInstanceStaysOpenWithinTheHour() {
        lock().setPin("1234")
        pass(OPEN_MILLIS - 1)
        assertEquals(LockState.OPEN, lock().state)
        pass(1)
        assertEquals(LockState.LOCKED, lock().state)
    }

    @Test fun refreshDoesNotExtendOrReopen() {
        val lock = lock()
        lock.setPin("1234")
        repeat(6) { pass(OPEN_MILLIS / 6); lock.refresh() }
        assertEquals(LockState.LOCKED, lock.state)
        lock.touch()
        assertEquals(LockState.LOCKED, lock.state)
    }

    @Test fun neverLocksDuringUseAndOneHourAfterTheLastUse() {
        val lock = lock()
        lock.setPin("1234")
        repeat(300) { pass(60_000); lock.touch() }
        assertEquals(LockState.OPEN, lock.state)
        pass(OPEN_MILLIS - 1)
        assertEquals(LockState.OPEN, lock().state)
        pass(1)
        lock.refresh()
        assertEquals(LockState.LOCKED, lock.state)
    }

    @Test fun touchAfterTheHourLocksInsteadOfExtending() {
        val lock = lock()
        lock.setPin("1234")
        pass(OPEN_MILLIS)
        lock.touch()
        assertEquals(LockState.LOCKED, lock.state)
        assertEquals(LockState.LOCKED, lock().state)
    }

    @Test fun checkDoesNotOpenButUnlockDoes() {
        lock().setPin("1234")
        pass(OPEN_MILLIS)
        val lock = lock()
        assertEquals(PinResult.Ok, lock.check("1234"))
        assertEquals(LockState.LOCKED, lock.state)
        assertEquals(PinResult.Wrong(0), lock.unlock("4321"))
        assertEquals(PinResult.Ok, lock.unlock("1234"))
        assertEquals(LockState.OPEN, lock.state)
        assertEquals(OPEN_MILLIS, lock.openLeft())
    }

    @Test fun fiveFailuresBlockEvenTheRightPin() {
        val lock = lock()
        lock.setPin("1234")
        pass(OPEN_MILLIS)
        lock.refresh()
        fail(lock, 4)
        assertEquals(PinResult.Wrong(30_000), lock.check("0000"))
        assertEquals(PinResult.Wait(30_000), lock.unlock("1234"))
        assertEquals(LockState.LOCKED, lock.state)
        pass(30_000)
        assertEquals(PinResult.Ok, lock.unlock("1234"))
    }

    @Test fun waitsGrow() {
        val lock = lock()
        lock.setPin("1234")
        fail(lock, 4)
        for (wait in listOf(30_000L, 60_000L, 300_000L, 900_000L, 900_000L)) {
            assertEquals(PinResult.Wrong(wait), lock.check("0000"))
            assertEquals(wait, lock.waitLeft())
            pass(wait)
        }
    }

    @Test fun successResetsTheCount() {
        val lock = lock()
        lock.setPin("1234")
        fail(lock, 4)
        lock.check("1234")
        fail(lock, 4)
        assertEquals(0L, lock.waitLeft())
    }

    @Test fun waitSurvivesNewInstanceAndReboot() {
        lock().setPin("1234")
        fail(lock(), 5)
        pass(10_000)
        assertEquals(20_000L, lock().waitLeft())
        reboot()
        assertEquals(30_000L, lock().waitLeft())
        pass(10_000)
        assertEquals(PinResult.Wait(20_000), lock().check("1234"))
        pass(20_000)
        assertEquals(PinResult.Ok, lock().check("1234"))
    }

    @Test fun unreadablePinStaysLocked() {
        lock().setPin("1234")
        pass(OPEN_MILLIS)
        box.broken = true
        val lock = lock()
        assertEquals(LockState.LOCKED, lock.state)
        assertTrue(LockStore(prefs) { box }.hasPin)
        assertEquals(PinResult.Wrong(0), lock.unlock("1234"))
        assertEquals(LockState.LOCKED, lock.state)
    }

    @Test fun clearRemovesEverything() {
        val lock = lock()
        lock.setPin("1234")
        lock.fingerprint = false
        fail(lock, 5)
        lock.clear()
        assertEquals(LockState.NO_PIN, lock.state)
        assertTrue(lock.fingerprint)
        assertEquals(0L, lock.waitLeft())
        assertTrue(prefs.all.isEmpty())
    }

    @Test fun fingerprintOpensAndForgetsFailures() {
        lock().setPin("1234")
        pass(OPEN_MILLIS)
        val lock = lock()
        fail(lock, 5)
        lock.unlockWithFingerprint()
        assertEquals(LockState.OPEN, lock.state)
        assertEquals(0L, lock.waitLeft())
    }

    @Test fun disabledFingerprintDoesNothing() {
        lock().setPin("1234")
        lock().fingerprint = false
        pass(OPEN_MILLIS)
        val lock = lock()
        assertFalse(lock.fingerprint)
        lock.unlockWithFingerprint()
        assertEquals(LockState.LOCKED, lock.state)
    }

    @Test fun fingerprintWithoutPinDoesNothing() {
        val lock = lock()
        lock.unlockWithFingerprint()
        assertEquals(LockState.NO_PIN, lock.state)
    }
}
