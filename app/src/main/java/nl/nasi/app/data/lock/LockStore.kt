package nl.nasi.app.data.lock

import nl.nasi.app.data.settings.PasswordBox
import nl.nasi.app.data.settings.Prefs

/** Bewaart de gegevens van het slot. [makeCipher] pas aanroepen als er echt een pincode is. */
class LockStore(private val prefs: Prefs, makeCipher: () -> PasswordBox) {
    private val cipher by lazy(makeCipher)

    /** Ook waar als de pincode niet meer te ontsleutelen is: dan blijft de app dicht. */
    val hasPin: Boolean get() = prefs.getString(PIN, null) != null

    /** Null zonder pincode, en ook als ontsleutelen niet lukt. */
    fun pinHash(): String? {
        val stored = prefs.getString(PIN, null) ?: return null
        return runCatching { cipher.decrypt(stored) }.getOrNull()
    }

    fun savePin(hash: String) {
        val encrypted = cipher.encrypt(hash)
        prefs.edit(commit = true) { putString(PIN, encrypted) }
    }

    /** Wanneer de app het laatst gebruikt is. Mag kwijtraken: dan gaat de app eerder op slot, nooit later. */
    var usedAt: Moment?
        get() = moment(USED_AT)
        set(value) = prefs.edit {
            if (value == null) remove(USED_AT) else putString(USED_AT, text(value))
        }

    val failures: Int get() = prefs.getInt(FAILURES, 0)

    val failedAt: Moment? get() = moment(FAILED_AT)

    fun saveFailures(count: Int, at: Moment) = prefs.edit(commit = true) {
        putInt(FAILURES, count)
        putString(FAILED_AT, text(at))
    }

    fun clearFailures() = prefs.edit(commit = true) {
        remove(FAILURES)
        remove(FAILED_AT)
    }

    var fingerprint: Boolean
        get() = prefs.getBoolean(FINGERPRINT, true)
        set(value) = prefs.edit(commit = true) { putBoolean(FINGERPRINT, value) }

    fun clear() = prefs.edit(commit = true) { clear() }

    private fun text(moment: Moment) = "${moment.boot}:${moment.elapsed}"

    private fun moment(key: String): Moment? {
        val parts = prefs.getString(key, null)?.split(":") ?: return null
        val boot = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val elapsed = parts.getOrNull(1)?.toLongOrNull() ?: return null
        return Moment(boot, elapsed)
    }

    private companion object {
        const val PIN = "pin"
        const val USED_AT = "usedAt"
        const val FAILURES = "failures"
        const val FAILED_AT = "failedAt"
        const val FINGERPRINT = "fingerprint"
    }
}
