package io.github.tobinstultiens.setsmith.core.data.update

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import io.github.tobinstultiens.setsmith.core.domain.update.ApkFacts
import io.github.tobinstultiens.setsmith.core.domain.update.InstalledFacts
import java.io.File
import java.security.MessageDigest

/**
 * Reads package name, version code and signing certificates with the system's own package parser (UPD-01).
 *
 * The signers compared are the **current** ones, of the APK and of the installed app alike:
 * - Android 9 (API 28) and later: `GET_SIGNING_CERTIFICATES`, then `SigningInfo.apkContentsSigners`, the
 *   certificates that sign the APK now. The rotation history (`signingCertificateHistory`) is deliberately not used:
 *   an APK signed with a new key that only names ours in its history is refused, the conservative choice.
 * - Android 8.0 and 8.1 (API 26, 27), where that flag does not exist: `GET_SIGNATURES`, then
 *   `PackageInfo.signatures`, which lists every signer of the APK (those versions know no key rotation). Lint warns
 *   about `GET_SIGNATURES` because Android 4.4 and older returned only the first signer of a multi-signer APK; the
 *   app runs on API 26 and later, and the comparison needs the whole set to be equal.
 *
 * Each certificate is compared by the SHA-256 of its encoded bytes.
 */
internal class PackageManagerApkInspector(
    private val context: Context,
) : ApkInspector {
    private val packageManager: PackageManager get() = context.packageManager

    override fun inspect(apk: File): ApkFacts? {
        val info = archiveInfo(apk) ?: return null
        val packageName = info.packageName ?: return null
        return ApkFacts(packageName, PackageInfoCompat.getLongVersionCode(info), signersOf(info))
    }

    override fun installed(): InstalledFacts {
        val info = installedInfo()
        return InstalledFacts(info.packageName, PackageInfoCompat.getLongVersionCode(info), signersOf(info))
    }

    @SuppressLint("PackageManagerGetSignatures")
    private fun signatureFlag(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun archiveInfo(apk: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apk.path,
                PackageManager.PackageInfoFlags.of(signatureFlag().toLong()),
            )
        } else {
            packageManager.getPackageArchiveInfo(apk.path, signatureFlag())
        }

    @SuppressLint("PackageManagerGetSignatures")
    private fun installedInfo(): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(signatureFlag().toLong()),
            )
        } else {
            packageManager.getPackageInfo(context.packageName, signatureFlag())
        }

    private fun signersOf(info: PackageInfo): Set<String> {
        val signatures: Array<Signature>? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
        return signatures.orEmpty().mapTo(mutableSetOf()) { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).toHex()
        }
    }
}
