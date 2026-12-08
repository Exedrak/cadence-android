package dev.exedrak.cadence.core.update.install

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.update.UpdateException
import dev.exedrak.cadence.core.update.UpdateFailure
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

internal fun interface ApkVerifier {
    /** @throws UpdateException unless [apk] is a newer build of this app signed with the installed app's key. */
    fun verify(apk: File)
}

/**
 * Checks a downloaded APK before the system sees it. Android would reject a different key on its own; checking
 * here turns that into a clear message and never shows the user an install prompt for a file that can't work.
 */
internal class PackageManagerApkVerifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ApkVerifier {
        override fun verify(apk: File) {
            val packageManager = context.packageManager
            val archive =
                packageManager.getPackageArchiveInfo(apk.path, signingFlags())
                    ?: throw UpdateException(UpdateFailure.NOT_TRUSTED, "Not an APK")
            val installed = packageManager.getPackageInfo(context.packageName, signingFlags())

            if (archive.packageName != context.packageName) {
                throw UpdateException(UpdateFailure.NOT_TRUSTED, "Different app: ${archive.packageName}")
            }
            if (PackageInfoCompat.getLongVersionCode(archive) <= PackageInfoCompat.getLongVersionCode(installed)) {
                throw UpdateException(UpdateFailure.NOT_TRUSTED, "Not newer than the installed build")
            }
            val expected = installed.signerDigests()
            if (expected.isEmpty() || archive.signerDigests() != expected) {
                throw UpdateException(UpdateFailure.NOT_TRUSTED, "Signed with a different key")
            }
        }

        private fun signingFlags(): Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }

        /** SHA-256 of each signing certificate; comparing digests avoids holding certificate objects. */
        private fun PackageInfo.signerDigests(): Set<String> {
            val signatures =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    signingInfo?.apkContentsSigners
                } else {
                    @Suppress("DEPRECATION")
                    signatures
                }
            return signatures.orEmpty().mapTo(mutableSetOf()) { signature ->
                MessageDigest
                    .getInstance(
                        "SHA-256",
                    ).digest(signature.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }
        }
    }
