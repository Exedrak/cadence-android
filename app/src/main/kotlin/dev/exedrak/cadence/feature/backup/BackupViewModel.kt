package dev.exedrak.cadence.feature.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.repository.BackupRepository
import dev.exedrak.cadence.core.domain.repository.RestoreResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** What the backup section shows. */
data class BackupUiState(
    val progress: BackupProgress = BackupProgress.Idle,
    /** A file the user picked to restore, waiting for them to confirm that it replaces everything. */
    val pendingRestore: Uri? = null,
)

sealed interface BackupProgress {
    data object Idle : BackupProgress

    data object Working : BackupProgress

    data object Exported : BackupProgress

    data class Restored(
        val activities: Int,
        val projects: Int,
    ) : BackupProgress

    data object NotABackup : BackupProgress

    data object NewerVersion : BackupProgress

    /** The file could not be read or written. */
    data object FileFailed : BackupProgress
}

sealed interface BackupEvent {
    /** The user chose where to save a backup. */
    data class Export(
        val uri: Uri,
    ) : BackupEvent

    /** The user picked a file to restore; it is not restored until they confirm. */
    data class RestorePicked(
        val uri: Uri,
    ) : BackupEvent

    data object ConfirmRestore : BackupEvent

    data object CancelRestore : BackupEvent
}

@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val backup: BackupRepository,
        private val files: BackupFiles,
        private val clock: Clock,
    ) : ViewModel() {
        private val state = MutableStateFlow(BackupUiState())
        val uiState: StateFlow<BackupUiState> = state.asStateFlow()

        /** A name for a new backup file, such as `cadence-2026-12-08.json`. */
        fun suggestedFileName(): String = "cadence-${LocalDate.now(clock)}.json"

        fun onEvent(event: BackupEvent) {
            when (event) {
                is BackupEvent.Export -> {
                    launchWork {
                        files.write(event.uri, backup.export())
                        BackupProgress.Exported
                    }
                }

                is BackupEvent.RestorePicked -> {
                    state.update { it.copy(pendingRestore = event.uri) }
                }

                BackupEvent.CancelRestore -> {
                    state.update { it.copy(pendingRestore = null) }
                }

                BackupEvent.ConfirmRestore -> {
                    restorePending()
                }
            }
        }

        private fun restorePending() {
            val uri = state.value.pendingRestore ?: return
            state.update { it.copy(pendingRestore = null) }
            launchWork {
                when (val result = backup.restore(files.read(uri))) {
                    is RestoreResult.Restored -> BackupProgress.Restored(result.activities, result.projects)
                    RestoreResult.Invalid -> BackupProgress.NotABackup
                    RestoreResult.NewerVersion -> BackupProgress.NewerVersion
                }
            }
        }

        private fun launchWork(work: suspend () -> BackupProgress) {
            if (state.value.progress == BackupProgress.Working) return
            state.update { it.copy(progress = BackupProgress.Working) }
            viewModelScope.launch {
                val progress =
                    try {
                        work()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        BackupProgress.FileFailed
                    } catch (e: SecurityException) {
                        BackupProgress.FileFailed
                    }
                state.update { it.copy(progress = progress) }
            }
        }
    }
