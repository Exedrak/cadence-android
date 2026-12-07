package dev.exedrak.cadence.feature.agenda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.ui.format.relativeDayText
import dev.exedrak.cadence.ui.format.rememberTimeFormatter
import java.time.LocalDate

/** Actions for one occurrence: change its status for this date only, or edit the whole activity. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OccurrenceActionsSheet(
    entry: AgendaEntry,
    today: LocalDate,
    onStatusChange: (OccurrenceStatus) -> Unit,
    onEditActivity: () -> Unit,
    onDismiss: () -> Unit,
) {
    val timeFormatter = rememberTimeFormatter()
    val interval = entry.occurrence.interval
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                text = entry.activity.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Text(
                text =
                    "${relativeDayText(entry.occurrence.date, today)} · " +
                        "${timeFormatter.format(interval.start)} – ${timeFormatter.format(interval.end)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            statusActions(entry.status).forEach { (status, label) ->
                SheetAction(stringResource(label)) {
                    onStatusChange(status)
                    onDismiss()
                }
            }
            SheetAction(stringResource(R.string.action_edit_activity)) {
                onDismiss()
                onEditActivity()
            }
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    onClick: () -> Unit,
) {
    ListItem(headlineContent = { Text(label) }, modifier = Modifier.clickable(onClick = onClick))
}

/** Every status except the current one, each with its action label. */
private fun statusActions(current: OccurrenceStatus): List<Pair<OccurrenceStatus, Int>> =
    listOf(
        OccurrenceStatus.DONE to R.string.action_mark_done,
        OccurrenceStatus.SKIPPED to R.string.action_skip_occurrence,
        OccurrenceStatus.PENDING to R.string.action_mark_pending,
    ).filter { it.first != current }
