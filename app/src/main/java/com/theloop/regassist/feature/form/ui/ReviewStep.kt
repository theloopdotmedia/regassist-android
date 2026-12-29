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
import com.theloop.regassist.core.ui.toDisplayString
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.normalized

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
    // Show exactly what will be saved.
    val form = draft.normalized()
    ReviewSection(R.string.section_owner, FormStep.Owner, onEdit) {
        ReviewRow(R.string.label_owner_name, form.owner.name)
        ReviewRow(R.string.label_mobile, form.owner.mobile)
        ReviewRow(R.string.label_pin_code, form.owner.pinCode)
    }
    ReviewSection(R.string.section_vehicle, FormStep.Vehicle, onEdit) {
        val vehicle = form.vehicle
        ReviewRow(R.string.label_maker, vehicle.maker)
        ReviewRow(R.string.label_model, vehicle.model)
        ReviewRow(R.string.label_variant, vehicle.variant)
        ReviewRow(R.string.label_fuel_type, vehicle.fuelType?.let { stringResource(it.label) }.orEmpty())
        ReviewRow(R.string.label_body_type, vehicle.bodyType?.let { stringResource(it.label) }.orEmpty())
        ReviewRow(
            R.string.label_cubic_capacity,
            if (vehicle.fuelType == FuelType.Electric) stringResource(R.string.not_applicable) else vehicle.cubicCapacity,
        )
        ReviewRow(R.string.label_seating_capacity, vehicle.seatingCapacity)
        ReviewRow(R.string.label_unladen_weight, vehicle.unladenWeight)
        ReviewRow(R.string.label_chassis, form.vehicle.chassisNumber)
        ReviewRow(R.string.label_engine, form.vehicle.engineNumber)
    }
    ReviewSection(R.string.section_finance, FormStep.FinanceInsurance, onEdit) {
        val hypothecated = form.finance.isHypothecated
        ReviewRow(R.string.label_hypothecated, stringResource(if (hypothecated) R.string.yes else R.string.no))
        if (hypothecated) ReviewRow(R.string.label_financier, form.finance.financierName)
    }
    ReviewSection(R.string.section_insurance, FormStep.FinanceInsurance, onEdit) {
        ReviewRow(R.string.label_policy_number, form.insurance.policyNumber)
        ReviewRow(R.string.label_valid_until, form.insurance.validUntil?.toDisplayString().orEmpty())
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

@Composable
private fun ReviewRow(@StringRes label: Int, value: String) {
    LabeledValue(label = stringResource(label), value = value.ifBlank { stringResource(R.string.not_entered) })
}
