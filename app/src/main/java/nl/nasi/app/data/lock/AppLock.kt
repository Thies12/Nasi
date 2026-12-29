package nl.nasi.app.data.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LockState { NO_PIN, LOCKED, OPEN }

sealed interface PinResult {
    data object Ok : PinResult
    data class Wrong(val waitMillis: Long) : PinResult
    data class Wait(val millis: Long) : PinResult
}

/**
 * Het slot op de app: open na de pincode of vingerafdruk, tot je de app een uur niet gebruikt.
 *
 * [setPin], [check] en [unlock] rekenen lang aan de hash: roep ze niet op de hoofdthread aan.
 */
class AppLock(private val store: LockStore, private val now: () -> Moment) {
    // Een poging tegelijk. Los van het slot op de toestand, zodat refresh niet op het hashen wacht.
    private val attempts = Any()

    // Compose-toestand: een wijziging in onStart staat meteen in het volgende beeld op het scherm.
    var state by mutableStateOf(
        when {
            !store.hasPin -> LockState.NO_PIN
            openLeft(store.usedAt, now()) > 0 -> LockState.OPEN
            else -> LockState.LOCKED
        },
    )
        private set

    private var fingerprintState by mutableStateOf(store.fingerprint)

    var fingerprint: Boolean
        get() = fingerprintState
        set(value) = synchronized(this) {
            store.fingerprint = value
            fingerprintState = value
        }

    /** Doet op slot als de app een uur niet gebruikt is. Doet nooit open. */
    @Synchronized
    fun refresh() {
        if (state == LockState.OPEN && openLeft() == 0L) state = LockState.LOCKED
    }

    /** De app is in gebruik: het uur begint opnieuw. Was het al om, dan gaat hij juist op slot. */
    @Synchronized
    fun touch() {
        refresh()
        if (state == LockState.OPEN) store.usedAt = now()
    }

    @Synchronized
    fun openLeft(): Long = openLeft(store.usedAt, now())

    fun setPin(pin: String) {
        require(pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }) { "Pincode moet $PIN_LENGTH cijfers zijn" }
        synchronized(attempts) {
            val hash = PinHash.make(pin)
            synchronized(this) {
                store.savePin(hash)
                store.clearFailures()
                open()
            }
        }
    }

    /** Controleert de pincode zonder open te doen. */
    fun check(pin: String): PinResult = synchronized(attempts) {
        val failures = synchronized(this) {
            val left = waitLeft()
            if (left > 0) return PinResult.Wait(left)
            // Eerst als fout tellen: de app afsluiten tijdens het rekenen geeft geen gratis poging.
            (store.failures + 1).also { store.saveFailures(it, now()) }
        }
        val hash = store.pinHash()
        if (hash == null || !PinHash.matches(pin, hash)) return PinResult.Wrong(waitAfter(failures))
        synchronized(this) { store.clearFailures() }
        PinResult.Ok
    }

    fun unlock(pin: String): PinResult = synchronized(attempts) {
        check(pin).also { result ->
            if (result == PinResult.Ok) synchronized(this) { if (store.hasPin) open() }
        }
    }

    /** Resterende wachttijd. Na opnieuw opstarten begint die vanaf nu opnieuw. */
    @Synchronized
    fun waitLeft(): Long {
        val failures = store.failures
        if (waitAfter(failures) == 0L) return 0
        val moment = now()
        val failedAt = store.failedAt
        if (failedAt == null || !follows(failedAt, moment)) store.saveFailures(failures, moment)
        return waitLeft(failures, store.failedAt, moment)
    }

    @Synchronized
    fun unlockWithFingerprint() {
        if (!store.hasPin || !fingerprint) return
        store.clearFailures()
        open()
    }

    @Synchronized
    fun clear() {
        store.clear()
        fingerprintState = store.fingerprint
        state = LockState.NO_PIN
    }

    private fun open() {
        store.usedAt = now()
        state = LockState.OPEN
    }
}
