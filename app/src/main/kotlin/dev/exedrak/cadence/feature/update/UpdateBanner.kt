package dev.exedrak.cadence.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.update.UpdateProgress

/** Offers a new version at the top of the agenda until the user updates or closes it. */
@Composable
fun UpdateBanner(
    modifier: Modifier = Modifier,
    viewModel: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val offer = state.offer
    // While an update runs, its dialog says what is happening.
    if (offer != null && state.progress == UpdateProgress.Idle) {
        UpdateBannerCard(
            update = offer,
            onUpdate = { viewModel.onEvent(UpdateEvent.Install(offer)) },
            onLater = { viewModel.onEvent(UpdateEvent.Dismiss(offer)) },
            modifier = modifier,
        )
    }
}

@Composable
fun UpdateBannerCard(
    update: AvailableUpdate,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(
                stringResource(R.string.update_available_title, "${update.version}"),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.update_available_body),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text(stringResource(R.string.update_action_later)) }
                TextButton(onClick = onUpdate) { Text(stringResource(R.string.update_action_update)) }
            }
        }
    }
}

/** An update for previews and screenshots. */
internal val previewUpdate =
    AvailableUpdate(
        version = AppVersion(0, 3, 0),
        downloadUrl = "https://github.com/Exedrak/cadence-android/releases/download/v0.3.0/app-release.apk",
        sizeBytes = 2_200_000,
        sha256 = null,
        notes = "### Added\n\n- Cadence finds and installs its own updates.\n- A settings screen.",
    )

@Preview
@Composable
private fun UpdateBannerPreview() {
    CadenceTheme(dynamicColor = false) { UpdateBannerCard(previewUpdate, {}, {}) }
}
