package com.theloop.regassist.feature.application.ui

import kotlinx.serialization.Serializable

/**
 * Opens a stored application on its documents, or on its form when [startOnForm]. [isNew] marks
 * one just created, which is discarded if it's left with nothing added.
 */
@Serializable
data class ApplicationRoute(val applicationId: Long, val isNew: Boolean = false, val startOnForm: Boolean = false) {
    companion object {
        // The arguments' keys, which type-safe navigation names after the properties.
        const val APPLICATION_ID = "applicationId"
        const val IS_NEW = "isNew"
    }
}
