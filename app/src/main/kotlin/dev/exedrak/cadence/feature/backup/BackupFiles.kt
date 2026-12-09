package dev.exedrak.cadence.feature.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject

/** Reads and writes the documents the user picks through the system file picker. */
interface BackupFiles {
    suspend fun write(
        uri: Uri,
        text: String,
    )

    suspend fun read(uri: Uri): String
}

class ContentResolverBackupFiles
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BackupFiles {
        override suspend fun write(
            uri: Uri,
            text: String,
        ) = withContext(Dispatchers.IO) {
            // "wt" truncates, so overwriting a longer file leaves no trailing bytes.
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException("$uri")
            stream.bufferedWriter().use { it.write(text) }
        }

        override suspend fun read(uri: Uri): String =
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException("$uri")
                stream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        out.write(buffer, 0, count)
                        if (out.size() > MAX_BYTES) throw IOException("$uri is larger than a backup can be")
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            }

        private companion object {
            /** Years of daily history are well under a megabyte; anything this big is not a backup. */
            const val MAX_BYTES = 16 * 1024 * 1024
        }
    }
