package dev.exedrak.cadence.core.update

import android.content.Intent
import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.domain.update.CheckForUpdate
import dev.exedrak.cadence.core.domain.update.UpdateCheckResult
import dev.exedrak.cadence.core.domain.update.UpdateSettings
import dev.exedrak.cadence.core.domain.update.newerThan
import dev.exedrak.cadence.core.update.di.UpdateScope
import dev.exedrak.cadence.core.update.install.ApkInstaller
import dev.exedrak.cadence.core.update.install.ApkVerifier
import dev.exedrak.cadence.core.update.install.InstallEvent
import dev.exedrak.cadence.core.update.install.InstallEvents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Where an update stands, from checking to the system's install prompt. */
public sealed interface UpdateProgress {
    public data object Idle : UpdateProgress

    public data object Checking : UpdateProgress

    /** A check the user asked for found nothing newer. */
    public data object UpToDate : UpdateProgress

    /** A check the user asked for failed; automatic checks fail silently. */
    public data object CheckFailed : UpdateProgress

    public data class Downloading(
        val update: AvailableUpdate,
        /** From 0 to 1. */
        val fraction: Float,
    ) : UpdateProgress

    /** The user must allow Cadence to install apps; [settings] opens the screen for it. */
    public data class NeedsPermission(
        val update: AvailableUpdate,
        val settings: Intent,
    ) : UpdateProgress

    /**
     * Handed to the system installer. While [confirmation] is set the app must show it once, then call
     * [UpdateManager.confirmationShown].
     */
    public data class Installing(
        val update: AvailableUpdate,
        val confirmation: Intent? = null,
    ) : UpdateProgress

    public data class Failed(
        val update: AvailableUpdate,
        val reason: UpdateFailure,
    ) : UpdateProgress
}

/**
 * Finds, downloads and installs new versions published on GitHub. It lives as long as the process, so a download
 * continues while the user moves between screens.
 */
@Singleton
public class UpdateManager
    @Inject
    internal constructor(
        private val checkForUpdate: CheckForUpdate,
        private val settings: UpdateSettings,
        private val installedApp: InstalledApp,
        private val downloader: ApkDownloader,
        private val verifier: ApkVerifier,
        private val installer: ApkInstaller,
        installEvents: InstallEvents,
        @param:UpdateScope private val scope: CoroutineScope,
    ) {
        private val state = MutableStateFlow<UpdateProgress>(UpdateProgress.Idle)
        private var work: Job? = null

        /** The version running now, as shown to the user. */
        public val installedVersion: AppVersion? get() = installedApp.version

        /** `false` for builds that can't update themselves, such as debug builds. */
        public val isSupported: Boolean get() = installedApp.canSelfUpdate

        public val progress: StateFlow<UpdateProgress> = state.asStateFlow()

        public val autoCheck: Flow<Boolean> = settings.autoCheck

        /** The newest known version above the installed one, even if its banner was closed. */
        public val available: Flow<AvailableUpdate?> =
            if (isSupported) settings.knownUpdate.map { it.newerThan(installedVersion!!) } else flowOf(null)

        /** What the banner offers: [available], unless the user closed the banner for that version. */
        public val offer: Flow<AvailableUpdate?> =
            combine(available, settings.dismissedVersion) { update, dismissed ->
                update?.takeIf { it.version != dismissed }
            }

        init {
            scope.launch { installEvents.flow.collect(::onInstallEvent) }
        }

        /** Runs the once-a-day check if the user allows it. Stays quiet on failure; the next start tries again. */
        public fun checkAutomatically() {
            if (!isSupported || work?.isActive == true) return
            work =
                scope.launch {
                    // A previous update has been installed, or abandoned: its APK is no longer needed.
                    downloader.clear()
                    try {
                        checkForUpdate.automatic(installedVersion!!)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Offline or GitHub unreachable.
                    }
                }
        }

        /** A check the user asked for; its outcome shows in [progress]. */
        public fun checkNow() {
            if (!isSupported || work?.isActive == true) return
            state.value = UpdateProgress.Checking
            work =
                scope.launch {
                    state.value =
                        try {
                            when (checkForUpdate.now(installedVersion!!)) {
                                UpdateCheckResult.UpToDate -> UpdateProgress.UpToDate

                                // The update shows through [available].
                                else -> UpdateProgress.Idle
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            UpdateProgress.CheckFailed
                        }
                }
        }

        public fun setAutoCheck(enabled: Boolean) {
            scope.launch { settings.setAutoCheck(enabled) }
        }

        /** Hides the banner for [update]; it stays available from the settings. */
        public fun dismiss(update: AvailableUpdate) {
            scope.launch { settings.setDismissedVersion(update.version) }
        }

        /** Downloads, checks and hands [update] to the system installer. */
        public fun install(update: AvailableUpdate) {
            if (!isSupported || work?.isActive == true) return
            if (!installer.canInstall()) {
                state.value = UpdateProgress.NeedsPermission(update, installer.permissionSettings())
                return
            }
            state.value = UpdateProgress.Downloading(update, 0f)
            work =
                scope.launch {
                    state.value =
                        try {
                            val apk =
                                downloader.download(update) { received ->
                                    val fraction = (received.toFloat() / update.sizeBytes).coerceIn(0f, 1f)
                                    state.update { current ->
                                        // Whole percents only, so the UI doesn't redraw for every buffer.
                                        val changed =
                                            (current as? UpdateProgress.Downloading)?.let {
                                                (it.fraction * 100).toInt() != (fraction * 100).toInt()
                                            } ?: true
                                        if (changed) UpdateProgress.Downloading(update, fraction) else current
                                    }
                                }
                            verifier.verify(apk)
                            state.value = UpdateProgress.Installing(update)
                            installer.install(apk)
                            // The installer answers through [onInstallEvent].
                            state.value
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: UpdateException) {
                            UpdateProgress.Failed(update, e.reason)
                        } catch (_: Exception) {
                            UpdateProgress.Failed(update, UpdateFailure.INSTALL)
                        }
                }
        }

        /** Stops a download in progress. */
        public fun cancel() {
            if (state.value !is UpdateProgress.Downloading) return
            work?.cancel()
            state.value = UpdateProgress.Idle
        }

        /** Call when the app comes back to the foreground: picks up an install waiting for the permission. */
        public fun onReturnToApp() {
            val waiting = state.value as? UpdateProgress.NeedsPermission ?: return
            if (installer.canInstall()) install(waiting.update)
        }

        /** The UI showed the system's confirmation screen. */
        public fun confirmationShown() {
            state.update { if (it is UpdateProgress.Installing) it.copy(confirmation = null) else it }
        }

        /**
         * Clears a finished check, a failure or a pending permission once the user has seen it. Also closes an install
         * the system never answered; a later answer is then ignored.
         */
        public fun acknowledge() {
            state.update {
                when (it) {
                    UpdateProgress.UpToDate,
                    UpdateProgress.CheckFailed,
                    is UpdateProgress.Failed,
                    is UpdateProgress.NeedsPermission,
                    is UpdateProgress.Installing,
                    -> UpdateProgress.Idle

                    else -> it
                }
            }
        }

        private fun onInstallEvent(event: InstallEvent) {
            state.update { current ->
                val installing = current as? UpdateProgress.Installing ?: return@update current
                when (event) {
                    is InstallEvent.NeedsConfirmation -> installing.copy(confirmation = event.confirmation)
                    InstallEvent.Cancelled -> UpdateProgress.Idle
                    is InstallEvent.Failed -> UpdateProgress.Failed(installing.update, UpdateFailure.INSTALL)
                }
            }
        }
    }
