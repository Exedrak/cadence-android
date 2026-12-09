package dev.exedrak.cadence.feature.backup

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.repository.BackupRepository
import dev.exedrak.cadence.core.domain.repository.RestoreResult
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class BackupTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val composeRule = createComposeRule()

    private val uri = Uri.parse("content://documents/backup.json")

    private class FakeBackup(
        var result: RestoreResult = RestoreResult.Restored(activities = 3, projects = 1),
    ) : BackupRepository {
        val restored = mutableListOf<String>()

        override suspend fun export(): String = "{backup}"

        override suspend fun restore(document: String): RestoreResult {
            restored += document
            return result
        }
    }

    private class FakeFiles : BackupFiles {
        val written = mutableMapOf<Uri, String>()
        var failing = false

        override suspend fun write(
            uri: Uri,
            text: String,
        ) {
            if (failing) throw IOException("disk full")
            written[uri] = text
        }

        override suspend fun read(uri: Uri): String = written[uri] ?: throw IOException("missing")
    }

    private val backup = FakeBackup()
    private val files = FakeFiles()
    private val viewModel =
        BackupViewModel(backup, files, Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC))

    @Test
    fun `export writes the backup to the chosen file`() =
        runTest {
            viewModel.onEvent(BackupEvent.Export(uri))

            assertThat(files.written[uri]).isEqualTo("{backup}")
            assertThat(viewModel.uiState.value.progress).isEqualTo(BackupProgress.Exported)
            assertThat(viewModel.suggestedFileName()).isEqualTo("cadence-2026-12-08.json")
        }

    @Test
    fun `a write failure is reported`() =
        runTest {
            files.failing = true

            viewModel.onEvent(BackupEvent.Export(uri))

            assertThat(viewModel.uiState.value.progress).isEqualTo(BackupProgress.FileFailed)
        }

    @Test
    fun `a picked file is restored only after confirming`() =
        runTest {
            files.written[uri] = "{saved}"

            viewModel.onEvent(BackupEvent.RestorePicked(uri))
            assertThat(backup.restored).isEmpty()
            viewModel.onEvent(BackupEvent.ConfirmRestore)

            assertThat(backup.restored).containsExactly("{saved}")
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState(BackupProgress.Restored(3, 1)))
        }

    @Test
    fun `cancelling leaves everything as it was`() =
        runTest {
            viewModel.onEvent(BackupEvent.RestorePicked(uri))
            viewModel.onEvent(BackupEvent.CancelRestore)

            assertThat(backup.restored).isEmpty()
            assertThat(viewModel.uiState.value).isEqualTo(BackupUiState())
        }

    @Test
    fun `a file that is not a backup is reported`() =
        runTest {
            files.written[uri] = "hello"
            backup.result = RestoreResult.Invalid

            viewModel.onEvent(BackupEvent.RestorePicked(uri))
            viewModel.onEvent(BackupEvent.ConfirmRestore)

            assertThat(viewModel.uiState.value.progress).isEqualTo(BackupProgress.NotABackup)
        }

    @Test
    fun `the section asks before replacing and reports the result`() {
        val events = mutableListOf<BackupEvent>()
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                BackupSection(BackupUiState(pendingRestore = uri), onExport = {}, onPickRestore = {}, onEvent = {
                    events +=
                        it
                })
            }
        }

        composeRule.onNodeWithText("Replace everything?").assertIsDisplayed()
        composeRule.onNodeWithText("Replace").performClick()

        assertThat(events).containsExactly(BackupEvent.ConfirmRestore)
    }

    @Test
    fun `the section reports a restore`() {
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                BackupSection(
                    BackupUiState(BackupProgress.Restored(3, 1)),
                    onExport = {},
                    onPickRestore = {},
                    onEvent = {},
                )
            }
        }

        composeRule.onNodeWithText("Restored 3 activities and 1 project.").assertIsDisplayed()
    }
}
