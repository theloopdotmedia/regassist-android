package com.theloop.regassist.core.config

import android.content.Context
import android.util.Log
import com.theloop.regassist.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection.HTTP_NOT_MODIFIED
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/** What [ConfigRepository.refresh] found. */
enum class RefreshResult {
    /** A newer config was downloaded and is now in use. */
    Updated,

    /** There's nothing newer that this version of the app can use. */
    UpToDate,

    /** The server couldn't be reached or sent something unusable; the config in use stays. */
    Failed,
}

/**
 * The app's [AppConfig], which changes when a newer version is downloaded.
 *
 * It starts from the downloaded copy in filesDir/config.json, unless the bundled
 * assets/config.json is newer (after an app update) or the copy no longer parses. A broken bundled
 * config throws in debug builds so it can't ship unnoticed; release builds fall back to the
 * downloaded copy. Reads files when first created, so it's first injected off the main thread
 * (see [com.theloop.regassist.RegAssistApp]).
 */
@Singleton
class ConfigRepository internal constructor(
    private val dir: File,
    private val readBundled: () -> String,
    private val client: OkHttpClient,
    private val url: String,
    private val failLoudly: Boolean,
    private val log: (String, Throwable?) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        dir = context.filesDir,
        readBundled = { context.assets.open(FILE_NAME).bufferedReader().use { it.readText() } },
        client = OkHttpClient.Builder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build(),
        url = BuildConfig.CONFIG_URL,
        failLoudly = BuildConfig.DEBUG,
        log = { message, error -> Log.w(TAG, message, error) },
    )

    private val cacheFile = File(dir, FILE_NAME)
    private val stateFile = File(dir, STATE_FILE_NAME)

    // One check at a time, so the daily worker and the Settings button can't interleave writes.
    private val lock = Mutex()

    private val _config = MutableStateFlow(load())
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    private val _lastCheckedAt = MutableStateFlow(readState().lastCheckedAt)

    /** When the server last answered a check, in epoch millis; null if it never has. */
    val lastCheckedAt: StateFlow<Long?> = _lastCheckedAt.asStateFlow()

    /**
     * Downloads the config unless the server says it hasn't changed (by ETag), and uses it if it
     * parses, is for a schema this app reads and is newer than the one in use. Anything else
     * keeps the current config and its file.
     */
    suspend fun refresh(): RefreshResult = lock.withLock {
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url)
                .apply { readState().etag?.let { header("If-None-Match", it) } }
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val result = when {
                        response.code == HTTP_NOT_MODIFIED -> RefreshResult.UpToDate
                        response.isSuccessful -> accept(response.body.string(), response.header("ETag"))
                        else -> {
                            log("Config check failed with HTTP ${response.code}", null)
                            return@use RefreshResult.Failed
                        }
                    }
                    markChecked()
                    result
                }
            } catch (e: IOException) {
                log("Couldn't check for a new config", e)
                RefreshResult.Failed
            }
        }
    }

    private fun accept(body: String, etag: String?): RefreshResult {
        val downloaded = try {
            parse(body, "downloaded")
        } catch (e: UnsupportedSchemaException) {
            // Meant for a newer app. Its ETag isn't kept, so this app reads it again once updated.
            log("Ignored a config for another schema", e)
            return RefreshResult.UpToDate
        } catch (e: InvalidConfigException) {
            log("Rejected the downloaded config", e)
            return RefreshResult.Failed
        }
        val isNewer = compareVersions(downloaded.version, _config.value.version) > 0
        if (isNewer) {
            cacheFile.writeAtomically(body)
            _config.value = downloaded
        }
        writeState(readState().copy(etag = etag))
        return if (isNewer) RefreshResult.Updated else RefreshResult.UpToDate
    }

    private fun markChecked() {
        val now = clock()
        writeState(readState().copy(lastCheckedAt = now))
        _lastCheckedAt.value = now
    }

    private fun load(): AppConfig {
        val bundled = try {
            parse(readBundled(), "bundled")
        } catch (e: InvalidConfigException) {
            if (failLoudly) throw IllegalStateException("assets/$FILE_NAME is invalid", e)
            log("The bundled config is invalid", e)
            null
        }
        // Equal versions keep the downloaded copy, which is listed first.
        val best = listOfNotNull(readCached(), bundled).maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
        return checkNotNull(best) { "No usable config: assets/$FILE_NAME is invalid and nothing was downloaded" }
    }

    // A copy this app can no longer read, say after an update, is removed so it's downloaded afresh.
    private fun readCached(): AppConfig? {
        if (!cacheFile.exists()) return null
        return try {
            parse(cacheFile.readText(), "downloaded")
        } catch (e: InvalidConfigException) {
            discardCached(e)
        } catch (e: IOException) {
            discardCached(e)
        }
    }

    private fun discardCached(reason: Exception): AppConfig? {
        log("Discarded the downloaded config", reason)
        cacheFile.delete()
        writeState(readState().copy(etag = null))
        return null
    }

    private fun parse(text: String, source: String): AppConfig {
        val parsed = ConfigParser.parse(text)
        if (parsed.ignoredKeys.isNotEmpty()) {
            log("The $source config has fields this app doesn't know, ignored: ${parsed.ignoredKeys}", null)
        }
        return parsed.config
    }

    private fun readState(): FetchState = try {
        if (stateFile.exists()) Json.decodeFromString<FetchState>(stateFile.readText()) else FetchState()
    } catch (e: IOException) {
        FetchState()
    } catch (e: SerializationException) {
        FetchState()
    }

    // Losing this only costs a full download or a blank "last checked", so failures are just logged.
    private fun writeState(state: FetchState) {
        try {
            stateFile.writeAtomically(Json.encodeToString(state))
        } catch (e: IOException) {
            log("Couldn't save the config check state", e)
        }
    }

    private companion object {
        const val TAG = "ConfigRepository"
        const val FILE_NAME = "config.json"
        const val STATE_FILE_NAME = "config_state.json"
        const val TIMEOUT_SECONDS = 30L
    }
}

/** The last download's ETag, sent back as If-None-Match, and when the server last answered. */
@Serializable
private data class FetchState(val etag: String? = null, val lastCheckedAt: Long? = null)

/** Replaces the file in one step: written to a temporary file first, then renamed over it. */
private fun File.writeAtomically(text: String) {
    val temp = File(parentFile, "$name.tmp")
    FileOutputStream(temp).use { out ->
        out.write(text.toByteArray())
        out.fd.sync()
    }
    Files.move(temp.toPath(), toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}
