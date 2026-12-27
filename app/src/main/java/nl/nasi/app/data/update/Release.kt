package nl.nasi.app.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Een uitgave op GitHub met de bijbehorende bestanden. */
data class Release(
    val version: AppVersion,
    val notes: String,
    val apkUrl: String,
    val checksumUrl: String,
    val size: Long,
)

object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Asset(val name: String = "", val browser_download_url: String = "", val size: Long = 0)

    @Serializable
    private data class Body(
        val tag_name: String = "",
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    /** null als dit geen bruikbare uitgave is. */
    fun parse(text: String): Release? {
        val release = runCatching { json.decodeFromString<Body>(text) }.getOrNull() ?: return null
        if (release.draft || release.prerelease) return null
        val version = AppVersion.parse(release.tag_name) ?: return null
        val apkName = "Nasi-$version.apk"
        val apk = release.assets.firstOrNull { it.name == apkName } ?: return null
        val checksum = release.assets.firstOrNull { it.name == "$apkName.sha256" } ?: return null
        return Release(version, release.body.orEmpty(), apk.browser_download_url, checksum.browser_download_url, apk.size)
    }
}
