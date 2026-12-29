package com.theloop.regassist.feature.form.domain

enum class FormStatus { Draft, Ready, Submitted }

/** Ready means every field is valid; submitted forms stay submitted. */
fun Form20.status(submitted: Boolean): FormStatus = when {
    submitted -> FormStatus.Submitted
    Form20Validator.validate(this).isEmpty() -> FormStatus.Ready
    else -> FormStatus.Draft
}
