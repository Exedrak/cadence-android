package dev.exedrak.cadence.core.update.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Receives the installer's answer for an update session. A successful update replaces this process, so success
 * needs no handling here; the system restarts the app and its package-replaced handling takes over.
 */
@AndroidEntryPoint
internal class InstallResultReceiver : BroadcastReceiver() {
    @Inject lateinit var events: InstallEvents

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        toEvent(intent)?.let(events::report)
    }

    internal companion object {
        /** The event for an installer status [intent], or `null` when there is nothing to report. */
        fun toEvent(intent: Intent): InstallEvent? =
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_SUCCESS -> {
                    null
                }

                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    IntentCompat
                        .getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        ?.let { InstallEvent.NeedsConfirmation(it) }
                        ?: InstallEvent.Failed("No confirmation screen")
                }

                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    InstallEvent.Cancelled
                }

                else -> {
                    InstallEvent.Failed(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
                }
            }
    }
}
