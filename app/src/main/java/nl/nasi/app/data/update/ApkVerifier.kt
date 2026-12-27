package nl.nasi.app.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import java.io.File

/** Controleert of een gedownload APK echt een nieuwere versie van deze app is. */
internal class ApkVerifier(private val context: Context) {

    fun isValidUpdate(apk: File): Boolean {
        val candidate = archiveInfo(apk) ?: return false
        val installed = context.packageManager.getPackageInfo(context.packageName, FLAGS)
        val candidateSigners = signers(candidate)
        return candidate.packageName == context.packageName &&
            candidate.longVersionCode > installed.longVersionCode &&
            candidateSigners.isNotEmpty() &&
            candidateSigners == signers(installed)
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(apk: File): PackageInfo? {
        val manager = context.packageManager
        val info = manager.getPackageArchiveInfo(apk.path, FLAGS)
        if (info != null && signers(info).isNotEmpty()) return info
        // Android 10 vult signingInfo niet altijd voor losse bestanden.
        return manager.getPackageArchiveInfo(apk.path, FLAGS or PackageManager.GET_SIGNATURES)
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<String> {
        val signatures = info.signingInfo?.apkContentsSigners ?: info.signatures
        return signatures?.map { it.toCharsString() }?.toSet().orEmpty()
    }

    private companion object {
        const val FLAGS = PackageManager.GET_SIGNING_CERTIFICATES
    }
}
