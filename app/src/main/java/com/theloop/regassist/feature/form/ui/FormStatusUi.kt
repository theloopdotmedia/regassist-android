package com.theloop.regassist.feature.form.ui

import androidx.annotation.StringRes
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.StatusTone
import com.theloop.regassist.feature.form.domain.FormStatus

// How a status is shown, the same on the home list and on Review.

@get:StringRes
internal val FormStatus.label: Int
    get() = when (this) {
        FormStatus.Draft -> R.string.status_draft
        FormStatus.Ready -> R.string.status_ready
        FormStatus.Submitted -> R.string.status_submitted
    }

internal val FormStatus.tone: StatusTone
    get() = when (this) {
        FormStatus.Draft -> StatusTone.Neutral
        FormStatus.Ready -> StatusTone.Info
        FormStatus.Submitted -> StatusTone.Success
    }
