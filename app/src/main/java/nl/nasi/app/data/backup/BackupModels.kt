package nl.nasi.app.data.backup

import kotlinx.serialization.Serializable
import nl.nasi.app.data.nas.NasPath

@Serializable
data class BackupAlbum(val id: String, val name: String)

/** Wat de gebruiker koos en hoe de laatste keer ging. */
@Serializable
data class BackupSettings(
    val enabled: Boolean = false,
    /** Null zolang er niet gekozen is: dan alleen het album van de camera. */
    val albums: List<BackupAlbum>? = null,
    val hour: Int = 21,
    val minute: Int = 0,
    /** Wanneer de laatste back-up helemaal klaar was; 0 is nog nooit. */
    val lastRun: Long = 0,
    val lastResult: String? = null,
    val lastError: String? = null,
)

/**
 * ON_PHONE: staat op de telefoon en de NAS. ASK: van de telefoon verwijderd, nog vragen. KEEP: blijft op de NAS.
 * TRASHED: in de prullenbak.
 */
enum class BackupStatus { ON_PHONE, ASK, KEEP, TRASHED }

/** Eén bestand dat op de NAS staat. */
@Serializable
data class BackupRecord(
    val mediaId: Long,
    val volume: String,
    val bucketId: String,
    /** De naam op de telefoon. */
    val name: String,
    /** De grootte op de telefoon. */
    val size: Long,
    val taken: Long,
    val nasPath: NasPath,
    val nasSize: Long = size,
    val status: BackupStatus = BackupStatus.ON_PHONE,
    val trashedAt: Long = 0,
    /** Waar het stond voor het naar de prullenbak ging. */
    val originalPath: NasPath? = null,
)

@Serializable
data class BackupData(
    val settings: BackupSettings = BackupSettings(),
    val records: List<BackupRecord> = emptyList(),
    /** Wanneer voor het laatst gevraagd is wat er weg mag. */
    val lastAskAt: Long = 0,
) {
    fun withStatus(status: BackupStatus): List<BackupRecord> = records.filter { it.status == status }
}
