package com.example.wallet

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Inspects the actual signing certificate(s) of the currently installed APK at runtime.
 *
 * Uses standard Android [PackageManager] APIs with zero additional permissions so users and
 * developers can verify the exact SHA-1 fingerprint of a published build (including Google Play
 * App Signing certificates that differ from the local debug or upload keystores).
 */
object AppSigningCertificateInspector {

    data class SigningCertificateInfo(
        val packageName: String,
        val sha1Fingerprints: List<String>
    ) {
        val primarySha1: String?
            get() = sha1Fingerprints.firstOrNull()
    }

    fun inspectInstalledApp(context: Context): SigningCertificateInfo {
        val pkgName = context.packageName
        val digests = runCatching {
            val pm = context.packageManager
            val rawCerts: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val signatures = when {
                    signingInfo == null -> emptyArray()
                    signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                    else -> signingInfo.signingCertificateHistory
                }
                signatures.map { it.toByteArray() }
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.map { it.toByteArray() }.orEmpty()
            }
            rawCerts.map(::formatSha1Digest).distinct()
        }.getOrDefault(emptyList())

        return SigningCertificateInfo(
            packageName = pkgName,
            sha1Fingerprints = digests
        )
    }

    fun formatSha1Digest(certificateBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(certificateBytes)
        return digest.joinToString(":") { byte -> "%02X".format(byte) }
    }
}
