package com.theloop.regassist.feature.form.domain

/**
 * A wizard step: one config section, named by its key, or [Review] after them all. Stored by
 * key; see [Form20Layout.stepFor] for reading one back.
 */
@JvmInline
value class FormStep(val key: String) {
    companion object {
        val Review = FormStep("review")
    }
}
