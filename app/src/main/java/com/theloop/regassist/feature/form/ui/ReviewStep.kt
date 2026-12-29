package com.theloop.regassist.feature.form.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.StatusChip
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.applies

@Composable
internal fun ReviewStep(
    draft: Form20,
    isSubmitted: Boolean,
    isSharing: Boolean,
    onEdit: (FormStep) -> Unit,
    onFixErrors: () -> Unit,
    onSharePdf: () -> Unit,
    onVahanCopy: () -> Unit,
) {
    val errorCount = Form20Validator.validate(draft).size
    ReviewStatus(errorCount, isSubmitted, onFixErrors)
    ReviewSection(R.string.section_owner, FormStep.Owner, onEdit) {
        FormStep.Owner.fields.forEach { ReviewRow(draft, it) }
    }
    ReviewSection(R.string.section_vehicle, FormStep.Vehicle, onEdit) {
        FormStep.Vehicle.fields.forEach { ReviewRow(draft, it) }
    }
    ReviewSection(R.string.section_finance, FormStep.FinanceInsurance, onEdit) {
        LabeledValue(
            label = stringResource(R.string.label_hypothecated),
            value = stringResource(if (draft.finance.isHypothecated) R.string.yes else R.string.no),
        )
        if (draft.applies(Form20Field.FinancierName)) ReviewRow(draft, Form20Field.FinancierName)
    }
    ReviewSection(R.string.section_insurance, FormStep.FinanceInsurance, onEdit) {
        ReviewRow(draft, Form20Field.InsurancePolicyNumber)
        ReviewRow(draft, Form20Field.InsuranceValidity)
    }
    // Outputs are only for forms that would pass at the RTO.
    SectionCard(title = stringResource(R.string.section_outputs)) {
        SecondaryButton(
            text = stringResource(R.string.action_share_pdf),
            onClick = onSharePdf,
            modifier = Modifier.fillMaxWidth(),
            enabled = errorCount == 0,
            loading = isSharing,
        )
        SecondaryButton(
            text = stringResource(R.string.action_vahan_copy),
            onClick = onVahanCopy,
            modifier = Modifier.fillMaxWidth(),
            enabled = errorCount == 0,
        )
    }
}

/** Whether the form is ready, already submitted, or still needs fixing. */
@Composable
private fun ReviewStatus(errorCount: Int, isSubmitted: Boolean, onFixErrors: () -> Unit) {
    val status = when {
        errorCount > 0 -> FormStatus.Draft
        isSubmitted -> FormStatus.Submitted
        else -> FormStatus.Ready
    }
    // Stacked, so the message keeps the full width at large font sizes.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(text = stringResource(status.label), tone = status.tone)
            Spacer(Modifier.weight(1f))
            if (status == FormStatus.Draft) {
                TextButton(onClick = onFixErrors) { Text(stringResource(R.string.action_fix)) }
            }
        }
        Text(
            text = when (status) {
                FormStatus.Draft -> pluralStringResource(R.plurals.review_errors, errorCount, errorCount)
                FormStatus.Ready -> stringResource(R.string.review_ready)
                FormStatus.Submitted -> stringResource(R.string.review_submitted)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ReviewSection(
    @StringRes title: Int,
    step: FormStep,
    onEdit: (FormStep) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionCard(
        title = stringResource(title),
        onEdit = { onEdit(step) },
        content = content,
    )
}

// Shows exactly what will be saved.
@Composable
private fun ReviewRow(form: Form20, field: Form20Field) {
    LabeledValue(label = stringResource(field.label), value = form.displayValue(field))
}
