package com.theloop.regassist.feature.form.ui

import androidx.annotation.StringRes
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.StatusTone
import com.theloop.regassist.feature.form.domain.ApplicationStatus

// How a status is shown, the same on the home list and on Review.

@get:StringRes
internal val ApplicationStatus.label: Int
    get() = when (this) {
        ApplicationStatus.DocumentsPending -> R.string.status_documents_pending
        ApplicationStatus.InReview -> R.string.status_in_review
        ApplicationStatus.FormGenerated -> R.string.status_form_generated
        ApplicationStatus.SubmittedToRto -> R.string.status_submitted_to_rto
        ApplicationStatus.Registered -> R.string.status_registered
        ApplicationStatus.Rejected -> R.string.status_rejected
    }

internal val ApplicationStatus.tone: StatusTone
    get() = when (this) {
        ApplicationStatus.DocumentsPending, ApplicationStatus.InReview -> StatusTone.Neutral
        ApplicationStatus.FormGenerated, ApplicationStatus.SubmittedToRto -> StatusTone.Info
        ApplicationStatus.Registered -> StatusTone.Success
        ApplicationStatus.Rejected -> StatusTone.Error
    }
