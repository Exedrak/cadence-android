package dev.exedrak.cadence.core.update

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.FakeUpdateSettings
import dev.exedrak.cadence.core.domain.testing.FakeUpdateSource
import dev.exedrak.cadence.core.domain.testing.sampleUpdate
import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.domain.update.CheckForUpdate
import dev.exedrak.cadence.core.update.install.ApkInstaller
import dev.exedrak.cadence.core.update.install.InstallEvent
import dev.exedrak.cadence.core.update.install.InstallEvents
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
class UpdateManagerTest {
    private val scope = TestScope(StandardTestDispatcher())
    private val source = FakeUpdateSource(latest = sampleUpdate("0.3.0"))
    private val settings = FakeUpdateSettings()
    private val downloader = FakeDownloader()
    private val installer = FakeInstaller()
    private val events = InstallEvents()
    private var verifierFailure: UpdateFailure? = null
    private var supported = true

    private val manager by lazy {
        UpdateManager(
            checkForUpdate = CheckForUpdate(source, settings) { Clock.systemUTC() },
            settings = settings,
            installedApp =
                object : InstalledApp {
                    override val version = AppVersion(0, 2, 0)
                    override val canSelfUpdate get() = supported
                },
            downloader = downloader,
            verifier = { verifierFailure?.let { throw UpdateException(it, "rejected") } },
            installer = installer,
            installEvents = events,
            scope = scope.backgroundScope,
        )
    }

    @Test
    fun `an automatic check offers the new version in a banner until it is dismissed`() =
        scope.runTest {
            manager.checkAutomatically()
            runCurrent()

            assertThat(manager.offer.first()).isEqualTo(sampleUpdate("0.3.0"))
            assertThat(downloader.cleared).isTrue()

            manager.dismiss(sampleUpdate("0.3.0"))
            runCurrent()
            assertThat(manager.offer.first()).isNull()
            assertThat(manager.available.first()).isEqualTo(sampleUpdate("0.3.0"))
        }

    @Test
    fun `a manual check reports up to date or failure`() =
        scope.runTest {
            source.latest = null
            manager.checkNow()
            runCurrent()
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.UpToDate)

            manager.acknowledge()
            source.failing = true
            manager.checkNow()
            runCurrent()
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.CheckFailed)
        }

    @Test
    fun `installing downloads, verifies, then waits for the system confirmation`() =
        scope.runTest {
            val update = sampleUpdate("0.3.0")
            manager.install(update)
            runCurrent()

            assertThat(installer.installed).containsExactly(downloader.file)
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.Installing(update))

            val confirmation = Intent("confirm")
            events.report(InstallEvent.NeedsConfirmation(confirmation))
            runCurrent()
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.Installing(update, confirmation))

            manager.confirmationShown()
            events.report(InstallEvent.Cancelled)
            runCurrent()
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.Idle)
        }

    @Test
    fun `without the install permission the user is sent to allow it, then the install resumes`() =
        scope.runTest {
            installer.allowed = false
            manager.install(sampleUpdate("0.3.0"))
            assertThat(manager.progress.value).isInstanceOf(UpdateProgress.NeedsPermission::class.java)
            assertThat(downloader.downloads).isEqualTo(0)

            installer.allowed = true
            manager.onReturnToApp()
            runCurrent()
            assertThat(installer.installed).hasSize(1)
        }

    @Test
    fun `a file that fails verification is never handed to the installer`() =
        scope.runTest {
            verifierFailure = UpdateFailure.NOT_TRUSTED
            manager.install(sampleUpdate("0.3.0"))
            runCurrent()

            assertThat(manager.progress.value)
                .isEqualTo(UpdateProgress.Failed(sampleUpdate("0.3.0"), UpdateFailure.NOT_TRUSTED))
            assertThat(installer.installed).isEmpty()
        }

    @Test
    fun `an installer failure is reported`() =
        scope.runTest {
            manager.install(sampleUpdate("0.3.0"))
            runCurrent()
            events.report(InstallEvent.Failed("conflict"))
            runCurrent()

            assertThat(manager.progress.value)
                .isEqualTo(UpdateProgress.Failed(sampleUpdate("0.3.0"), UpdateFailure.INSTALL))
        }

    @Test
    fun `a download can be cancelled`() =
        scope.runTest {
            downloader.hang = true
            manager.install(sampleUpdate("0.3.0"))
            runCurrent()
            assertThat(manager.progress.value).isInstanceOf(UpdateProgress.Downloading::class.java)

            manager.cancel()
            runCurrent()
            assertThat(manager.progress.value).isEqualTo(UpdateProgress.Idle)
            assertThat(installer.installed).isEmpty()
        }

    @Test
    fun `builds that can't update themselves never check or offer anything`() =
        scope.runTest {
            supported = false
            settings.knownUpdate.value = sampleUpdate("0.3.0")

            manager.checkAutomatically()
            manager.checkNow()
            runCurrent()

            assertThat(source.calls).isEqualTo(0)
            assertThat(manager.offer.first()).isNull()
        }

    private class FakeDownloader : ApkDownloader {
        val file = File("cadence.apk")
        var downloads = 0
        var cleared = false
        var hang = false

        override suspend fun download(
            update: AvailableUpdate,
            onProgress: (Long) -> Unit,
        ): File {
            downloads++
            if (hang) awaitCancellation()
            onProgress(update.sizeBytes)
            return file
        }

        override suspend fun clear() {
            cleared = true
        }
    }

    private class FakeInstaller : ApkInstaller {
        var allowed = true
        val installed = mutableListOf<File>()

        override fun canInstall() = allowed

        override fun permissionSettings() = Intent("allow")

        override suspend fun install(apk: File) {
            installed += apk
        }
    }
}
