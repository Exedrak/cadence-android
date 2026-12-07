package dev.exedrak.cadence.core.scheduling

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.alerts.AlertCursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/** Stores the reminder cursor as epoch milliseconds in a private preferences file. */
internal class SharedPreferencesAlertCursor
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AlertCursor {
        private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

        override suspend fun lastCheckedAt(): Instant? =
            withContext(Dispatchers.IO) {
                preferences.getLong(KEY_LAST_CHECKED, NONE).takeIf { it != NONE }?.let(Instant::ofEpochMilli)
            }

        override suspend fun setLastCheckedAt(at: Instant) {
            withContext(Dispatchers.IO) {
                // commit(): the value must be on disk before a broadcast receiver lets the process die.
                preferences.edit(commit = true) { putLong(KEY_LAST_CHECKED, at.toEpochMilli()) }
            }
        }

        private companion object {
            const val FILE_NAME = "alert_cursor"
            const val KEY_LAST_CHECKED = "last_checked_at"
            const val NONE = Long.MIN_VALUE
        }
    }
