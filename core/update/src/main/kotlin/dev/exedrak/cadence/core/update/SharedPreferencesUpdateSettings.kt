package dev.exedrak.cadence.core.update

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.domain.update.UpdateSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Update settings in a private preferences file. The remembered update is stored as JSON. */
@Singleton
internal class SharedPreferencesUpdateSettings
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : UpdateSettings {
        private val preferences: SharedPreferences by lazy {
            context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        }

        override val autoCheck: Flow<Boolean> = observe { getBoolean(KEY_AUTO_CHECK, true) }

        override val knownUpdate: Flow<AvailableUpdate?> = observe { getString(KEY_KNOWN_UPDATE, null)?.let(::decode) }

        override val dismissedVersion: Flow<AppVersion?> =
            observe { getString(KEY_DISMISSED_VERSION, null)?.let(AppVersion::parse) }

        override suspend fun setAutoCheck(enabled: Boolean) = write { putBoolean(KEY_AUTO_CHECK, enabled) }

        override suspend fun lastCheckedAt(): Instant? =
            withContext(Dispatchers.IO) {
                preferences.getLong(KEY_LAST_CHECKED, NONE).takeIf { it != NONE }?.let(Instant::ofEpochMilli)
            }

        override suspend fun setLastCheckedAt(at: Instant) = write { putLong(KEY_LAST_CHECKED, at.toEpochMilli()) }

        override suspend fun setKnownUpdate(update: AvailableUpdate?) =
            write {
                if (update == null) remove(KEY_KNOWN_UPDATE) else putString(KEY_KNOWN_UPDATE, encode(update))
            }

        override suspend fun setDismissedVersion(version: AppVersion?) =
            write {
                if (version == null) remove(KEY_DISMISSED_VERSION) else putString(KEY_DISMISSED_VERSION, "$version")
            }

        private fun <T> observe(read: SharedPreferences.() -> T): Flow<T> =
            callbackFlow {
                // Held here: SharedPreferences keeps only a weak reference to its listeners.
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, _ -> trySend(prefs.read()) }
                preferences.registerOnSharedPreferenceChangeListener(listener)
                send(preferences.read())
                awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
            }.distinctUntilChanged().flowOn(Dispatchers.IO)

        private suspend fun write(change: SharedPreferences.Editor.() -> Unit) {
            withContext(Dispatchers.IO) { preferences.edit(action = change) }
        }

        /** A stored form independent of the domain class, so renaming a property never loses the saved offer. */
        @Serializable
        private data class StoredUpdate(
            val version: String,
            val url: String,
            val size: Long,
            val sha256: String? = null,
            val notes: String = "",
        )

        private fun encode(update: AvailableUpdate): String =
            json.encodeToString(
                StoredUpdate.serializer(),
                StoredUpdate("${update.version}", update.downloadUrl, update.sizeBytes, update.sha256, update.notes),
            )

        /** `null` for anything unreadable: the next check simply finds the update again. */
        private fun decode(text: String): AvailableUpdate? =
            runCatching {
                val stored = json.decodeFromString(StoredUpdate.serializer(), text)
                AvailableUpdate(
                    version = requireNotNull(AppVersion.parse(stored.version)),
                    downloadUrl = stored.url,
                    sizeBytes = stored.size,
                    sha256 = stored.sha256,
                    notes = stored.notes,
                )
            }.getOrNull()

        private companion object {
            const val FILE_NAME = "update_settings"
            const val KEY_AUTO_CHECK = "auto_check"
            const val KEY_LAST_CHECKED = "last_checked_at"
            const val KEY_KNOWN_UPDATE = "known_update"
            const val KEY_DISMISSED_VERSION = "dismissed_version"
            const val NONE = Long.MIN_VALUE
            val json = Json { ignoreUnknownKeys = true }
        }
    }
