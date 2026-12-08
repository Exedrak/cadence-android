package dev.exedrak.cadence.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.update.UpdateManager
import dev.exedrak.cadence.core.update.UpdateProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class UpdateUiState(
    /** `false` for builds that can't update themselves. */
    val supported: Boolean,
    val installedVersion: String?,
    val autoCheck: Boolean = true,
    /** The newest version above the installed one. */
    val available: AvailableUpdate? = null,
    /** What the agenda banner offers: [available] unless its banner was closed. */
    val offer: AvailableUpdate? = null,
    val progress: UpdateProgress = UpdateProgress.Idle,
)

sealed interface UpdateEvent {
    data object AppStarted : UpdateEvent

    data object ReturnedToApp : UpdateEvent

    data object CheckNow : UpdateEvent

    data class Install(
        val update: AvailableUpdate,
    ) : UpdateEvent

    data class Dismiss(
        val update: AvailableUpdate,
    ) : UpdateEvent

    data class AutoCheckChanged(
        val enabled: Boolean,
    ) : UpdateEvent

    data object ConfirmationShown : UpdateEvent

    data object Cancel : UpdateEvent

    /** The user saw a result (up to date, failure) or closed the permission request. */
    data object Acknowledge : UpdateEvent
}

@HiltViewModel
class UpdateViewModel
    @Inject
    constructor(
        private val manager: UpdateManager,
    ) : ViewModel() {
        private val initial =
            UpdateUiState(supported = manager.isSupported, installedVersion = manager.installedVersion?.toString())

        val uiState: StateFlow<UpdateUiState> =
            combine(
                manager.autoCheck,
                manager.available,
                manager.offer,
                manager.progress,
            ) { auto, available, offer, progress ->
                initial.copy(autoCheck = auto, available = available, offer = offer, progress = progress)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initial)

        fun onEvent(event: UpdateEvent) {
            when (event) {
                UpdateEvent.AppStarted -> manager.checkAutomatically()
                UpdateEvent.ReturnedToApp -> manager.onReturnToApp()
                UpdateEvent.CheckNow -> manager.checkNow()
                is UpdateEvent.Install -> manager.install(event.update)
                is UpdateEvent.Dismiss -> manager.dismiss(event.update)
                is UpdateEvent.AutoCheckChanged -> manager.setAutoCheck(event.enabled)
                UpdateEvent.ConfirmationShown -> manager.confirmationShown()
                UpdateEvent.Cancel -> manager.cancel()
                UpdateEvent.Acknowledge -> manager.acknowledge()
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
