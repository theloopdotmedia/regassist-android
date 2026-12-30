package com.theloop.regassist.core.config

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ConfigRepositoryTest {

    private val dir: File = Files.createTempDirectory("config").toFile()
    private val cached = File(dir, "config.json")
    private val server = MockWebServer()
    private val bundled = bundledConfigJson()
    private val newer = bundled.withVersion("2027.02.1")

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() {
        server.close()
        dir.deleteRecursively()
    }

    private fun repository(bundledJson: String = bundled) =
        testConfigRepository(dir, server.url("/config.json").toString(), bundled = { bundledJson }, clock = { NOW })

    private fun respond(body: String, etag: String? = null) = server.enqueue(
        MockResponse.Builder().body(body).apply { etag?.let { addHeader("ETag", it) } }.build(),
    )

    @Test
    fun `starts from the bundled config when nothing was downloaded`() {
        assertEquals(bundledConfig, repository().config.value)
    }

    @Test
    fun `starts from the downloaded copy when it's newer than the bundled one`() {
        cached.writeText(newer)
        assertEquals("2027.02.1", repository().config.value.version)
    }

    @Test
    fun `an app update with a newer bundled config wins over an older download`() {
        cached.writeText(bundled.withVersion("2026.12.1"))
        assertEquals(bundledConfig.version, repository().config.value.version)
    }

    @Test
    fun `a downloaded copy that no longer parses is dropped`() {
        cached.writeText("{ broken")
        assertEquals(bundledConfig.version, repository().config.value.version)
        assertFalse(cached.exists())
    }

    @Test
    fun `a broken bundled config fails loudly`() {
        assertThrows(IllegalStateException::class.java) { repository(bundledJson = "{ broken") }
    }

    @Test
    fun `a newer download is used, saved and announced`() = runTest {
        val repository = repository()
        respond(newer, etag = "\"v2\"")

        assertEquals(RefreshResult.Updated, repository.refresh())

        assertEquals("2027.02.1", repository.config.value.version)
        assertEquals(newer, cached.readText())
        assertEquals(NOW, repository.lastCheckedAt.value)
        // Nothing left behind from the atomic write.
        assertEquals(setOf("config.json", "config_state.json"), dir.list()!!.toSet())
    }

    @Test
    fun `an unchanged config isn't downloaded again`() = runTest {
        val repository = repository()
        respond(newer, etag = "\"v2\"")
        repository.refresh()
        server.enqueue(MockResponse.Builder().code(304).build())

        assertEquals(RefreshResult.UpToDate, repository.refresh())

        server.takeRequest()
        assertEquals("\"v2\"", server.takeRequest().headers["If-None-Match"])
        assertEquals("2027.02.1", repository.config.value.version)
    }

    @Test
    fun `the ETag survives a restart`() = runTest {
        respond(newer, etag = "\"v2\"")
        repository().refresh()
        server.enqueue(MockResponse.Builder().code(304).build())

        val restarted = repository()
        restarted.refresh()

        server.takeRequest()
        assertEquals("\"v2\"", server.takeRequest().headers["If-None-Match"])
        assertEquals(NOW, restarted.lastCheckedAt.value)
    }

    @Test
    fun `an older or equal version is ignored`() = runTest {
        val repository = repository()
        respond(bundled.withVersion("2026.12.1"))
        respond(bundled)

        assertEquals(RefreshResult.UpToDate, repository.refresh())
        assertEquals(RefreshResult.UpToDate, repository.refresh())

        assertEquals(bundledConfig.version, repository.config.value.version)
        assertFalse(cached.exists())
    }

    @Test
    fun `a config for an unsupported schema is ignored`() = runTest {
        val repository = repository()
        respond(newer.edited { put("schemaVersion", kotlinx.serialization.json.JsonPrimitive(2)) }, etag = "\"v3\"")

        assertEquals(RefreshResult.UpToDate, repository.refresh())

        assertEquals(bundledConfig.version, repository.config.value.version)
        assertFalse(cached.exists())
        // Not remembered, so an updated app downloads it again.
        respond(newer)
        repository.refresh()
        server.takeRequest()
        assertNull(server.takeRequest().headers["If-None-Match"])
    }

    @Test
    fun `a corrupt download keeps the cached copy`() = runTest {
        cached.writeText(newer)
        val repository = repository()
        respond("{ \"schemaVersion\": 1, \"version\": \"2099.1.1\", \"form20\": ")

        assertEquals(RefreshResult.Failed, repository.refresh())

        assertEquals("2027.02.1", repository.config.value.version)
        assertEquals(newer, cached.readText())
    }

    @Test
    fun `a server error keeps the config and isn't counted as a check`() = runTest {
        val repository = repository()
        server.enqueue(MockResponse.Builder().code(500).build())

        assertEquals(RefreshResult.Failed, repository.refresh())

        assertEquals(bundledConfig.version, repository.config.value.version)
        assertNull(repository.lastCheckedAt.value)
    }

    @Test
    fun `an unreachable server keeps the config`() = runTest {
        val repository = testConfigRepository(dir)

        assertEquals(RefreshResult.Failed, repository.refresh())

        assertTrue(repository.config.value == bundledConfig)
    }

    private companion object {
        const val NOW = 1_767_000_000_000L
    }
}
