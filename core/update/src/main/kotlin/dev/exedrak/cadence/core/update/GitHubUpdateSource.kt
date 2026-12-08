package dev.exedrak.cadence.core.update

import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.domain.update.UpdateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/**
 * Reads the latest release of the public repository from the GitHub API.
 *
 * The request carries no account, token or identifier: only a generic user agent, which GitHub requires.
 */
internal class GitHubUpdateSource
    @Inject
    constructor() : UpdateSource {
        override suspend fun latest(): AvailableUpdate? =
            withContext(Dispatchers.IO) {
                val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT_MILLIS
                    connection.readTimeout = TIMEOUT_MILLIS
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    connection.setRequestProperty("User-Agent", "Cadence-Android")
                    when (val code = connection.responseCode) {
                        HttpURLConnection.HTTP_OK -> {
                            parseLatestRelease(connection.inputStream.bufferedReader().use { it.readText() })
                        }

                        // No release published yet.
                        HttpURLConnection.HTTP_NOT_FOUND -> {
                            null
                        }

                        else -> {
                            throw IOException("GitHub answered $code")
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            }

        private companion object {
            const val LATEST_RELEASE_URL = "https://api.github.com/repos/Exedrak/cadence-android/releases/latest"
            const val TIMEOUT_MILLIS = 15_000
        }
    }
