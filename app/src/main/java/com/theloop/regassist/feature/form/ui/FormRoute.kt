package com.theloop.regassist.feature.form.ui

import kotlinx.serialization.Serializable

/** Opens a saved form by id, or a new form with [NEW]. */
@Serializable
data class FormRoute(val formId: Long = NEW) {
    companion object {
        // Room ids start at 1, so 0 can't clash with a saved form.
        const val NEW = 0L

        /** The argument's key, which type-safe navigation names after the property. */
        const val FORM_ID = "formId"
    }
}
