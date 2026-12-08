package dev.exedrak.cadence.core.update.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

internal interface ApkInstaller {
    /** Whether the user allowed this app to install apps ("Install unknown apps"). */
    fun canInstall(): Boolean

    /** The system screen where the user allows it. */
    fun permissionSettings(): Intent

    /** Hands [apk] to the system installer; the outcome arrives through [InstallEvents]. */
    suspend fun install(apk: File)
}

internal class SessionApkInstaller
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ApkInstaller {
        override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

        override fun permissionSettings(): Intent =
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

        override suspend fun install(apk: File) {
            withContext(Dispatchers.IO) {
                val installer = context.packageManager.packageInstaller
                val params =
                    PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                        setAppPackageName(context.packageName)
                        setSize(apk.length())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            // Lets Android 12+ skip the prompt when it trusts this app as the installer; it asks otherwise.
                            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                        }
                    }
                val sessionId = installer.createSession(params)
                try {
                    installer.openSession(sessionId).use { session ->
                        session.openWrite("cadence.apk", 0, apk.length()).use { output ->
                            apk.inputStream().use { it.copyTo(output) }
                            session.fsync(output)
                        }
                        session.commit(resultReceiver(sessionId).intentSender)
                    }
                } catch (e: Exception) {
                    installer.abandonSession(sessionId)
                    throw e
                }
            }
        }

        private fun resultReceiver(sessionId: Int): PendingIntent {
            val intent = Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName)
            // Mutable: the installer adds the status to this explicit intent.
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            return PendingIntent.getBroadcast(context, sessionId, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        }
    }
