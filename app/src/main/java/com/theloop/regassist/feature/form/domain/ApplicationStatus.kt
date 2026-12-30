package com.theloop.regassist.feature.form.domain

/** Where an application is on its way to registration, in order. Stored, with a history of changes. */
enum class ApplicationStatus {
    DocumentsPending,
    InReview,
    FormGenerated,
    SubmittedToRto,
    Registered,
    Rejected,
    ;

    /** Whether the application has gone to the RTO, so the form is final. */
    val isSubmitted: Boolean get() = this >= SubmittedToRto
}
