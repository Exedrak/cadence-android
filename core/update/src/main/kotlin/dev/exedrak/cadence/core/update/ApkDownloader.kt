package dev.exedrak.cadence.core.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

internal interface ApkDownloader {
    /**
     * Downloads [update] and checks it against the published size and checksum.
     *
     * @param onProgress bytes received so far.
     * @throws UpdateException when the file can't be downloaded or doesn't match.
     */
    suspend fun download(
        update: AvailableUpdate,
        onProgress: (Long) -> Unit,
    ): File

    /** Deletes downloaded files; an installed update leaves its APK behind otherwise. */
    suspend fun clear()
}

/** Downloads into the app's cache, which the system may also clear when space runs low. */
internal class HttpApkDownloader
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ApkDownloader {
        private val directory get() = File(context.cacheDir, DIRECTORY)

        override suspend fun download(
            update: AvailableUpdate,
            onProgress: (Long) -> Unit,
        ): File =
            withContext(Dispatchers.IO) {
                clear()
                directory.mkdirs()
                val target = File(directory, "cadence-${update.version}.apk")
                val connection = URL(update.downloadUrl).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT_MILLIS
                    connection.readTimeout = TIMEOUT_MILLIS
                    connection.setRequestProperty("User-Agent", "Cadence-Android")
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        throw UpdateException(UpdateFailure.DOWNLOAD, "Download answered ${connection.responseCode}")
                    }
                    connection.inputStream.use { input -> saveVerified(input, target, update, onProgress) }
                } catch (e: IOException) {
                    target.delete()
                    throw UpdateException(UpdateFailure.DOWNLOAD, "Download failed", e)
                } finally {
                    connection.disconnect()
                }
                target
            }

        override suspend fun clear() {
            withContext(Dispatchers.IO) { directory.deleteRecursively() }
        }

        private companion object {
            const val DIRECTORY = "updates"
            const val TIMEOUT_MILLIS = 30_000
        }
    }

/**
 * Copies [input] to [target] while hashing it, then checks the size and SHA-256 published with [update].
 * Stops early if more bytes arrive than announced. [target] only exists if everything matched.
 */
internal suspend fun saveVerified(
    input: InputStream,
    target: File,
    update: AvailableUpdate,
    onProgress: (Long) -> Unit,
) {
    val partial = File(target.path + ".part")
    val digest = MessageDigest.getInstance("SHA-256")
    var received = 0L
    try {
        partial.outputStream().use { output ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                received += read
                if (received > update.sizeBytes) {
                    throw UpdateException(UpdateFailure.CORRUPT, "Larger than the published ${update.sizeBytes} bytes")
                }
                digest.update(buffer, 0, read)
                output.write(buffer, 0, read)
                onProgress(received)
            }
        }
        if (received != update.sizeBytes) {
            throw UpdateException(UpdateFailure.CORRUPT, "Got $received of ${update.sizeBytes} bytes")
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (update.sha256 != null && actual != update.sha256) {
            throw UpdateException(UpdateFailure.CORRUPT, "Checksum mismatch")
        }
        if (!partial.renameTo(target)) throw IOException("Couldn't move the download into place")
    } finally {
        partial.delete()
    }
}

private const val BUFFER_SIZE = 64 * 1024
