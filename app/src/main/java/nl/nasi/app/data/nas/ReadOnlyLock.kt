package nl.nasi.app.data.nas

import nl.nasi.app.BuildConfig

/**
 * Of deze versie van de app op deze NAS alleen mag kijken. Een testversie mag alleen schrijven op de test-NAS
 * van de emulator; elk ander adres blijft altijd op slot. De uitgebrachte app mag gewoon schrijven.
 */
fun NasAccount.isReadOnly(): Boolean =
    BuildConfig.READ_ONLY && "$host:$port" != BuildConfig.WRITABLE_TEST_NAS
