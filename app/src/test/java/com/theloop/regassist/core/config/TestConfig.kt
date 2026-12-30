package com.theloop.regassist.core.config

import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient

/** Unit tests run from the module directory, so the asset can be read straight from source. */
internal fun bundledConfigJson(): String = File("src/main/assets/config.json").readText()

internal val bundledConfig: AppConfig by lazy { ConfigParser.parse(bundledConfigJson()).config }

/**
 * A repository over the bundled config, keeping its files in [dir]. Its [url] is unreachable
 * unless a test passes a server's.
 */
internal fun testConfigRepository(
    dir: File = Files.createTempDirectory("config").toFile(),
    url: String = "http://127.0.0.1:1/config.json",
    bundled: () -> String = ::bundledConfigJson,
    clock: () -> Long = { 0L },
) = ConfigRepository(
    dir = dir,
    readBundled = bundled,
    client = OkHttpClient(),
    url = url,
    failLoudly = true,
    log = { _, _ -> },
    clock = clock,
)

/** This config JSON with [change] applied to its top-level object. */
internal fun String.edited(change: MutableMap<String, JsonElement>.() -> Unit): String =
    JsonObject(Json.parseToJsonElement(this).jsonObject.toMutableMap().apply(change)).toString()

internal fun String.withVersion(version: String): String = edited { put("version", JsonPrimitive(version)) }
