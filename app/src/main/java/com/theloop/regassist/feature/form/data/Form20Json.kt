package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.Form20
import kotlinx.serialization.json.Json

/**
 * How a [Form20] is stored. Fields missing from older rows take their defaults, and unknown keys
 * or option names (from a renamed enum) are ignored rather than failing to load the form.
 */
internal object Form20Json {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        // Stored explicitly, so changing a default later doesn't change saved forms.
        encodeDefaults = true
    }

    fun encode(form: Form20): String = json.encodeToString(Form20.serializer(), form)

    fun decode(text: String): Form20 = json.decodeFromString(Form20.serializer(), text)
}
