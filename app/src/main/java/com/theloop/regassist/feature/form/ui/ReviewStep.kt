package com.theloop.regassist.feature.form.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.theloop.regassist.core.ui.AppDropdown
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.StatusChip
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.DEALER_ITEM
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Layout
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormSection
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FormSwitch
import com.theloop.regassist.feature.form.domain.ItemOrder
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.isOn
import com.theloop.regassist.feature.settings.domain.DealerProfile
import com.theloop.regassist.feature.settings.domain.errors

@Composable
internal fun ReviewStep(
    layout: Form20Layout,
    form: Form20,
    status: ApplicationStatus,
    dealer: DealerProfile,
    isSharing: Boolean,
    onEdit: (FormStep) -> Unit,
    onFixErrors: () -> Unit,
    onStatusChange: (ApplicationStatus) -> Unit,
    onOpenSettings: () -> Unit,
    onSharePdf: () -> Unit,
    onVahanCopy: () -> Unit,
) {
    val errorCount = Form20Validator.validate(form, layout.requiredFields).size
    val dealerReady = dealer.errors().isEmpty()
    // Item 10 goes before the first section with a later item, as on the printed form.
    val dealerBefore = layout.sections.firstOrNull { section ->
        section.fields.any { spec -> spec.item?.let { ItemOrder.compare(it, DEALER_ITEM) > 0 } == true }
    }
    ReviewStatus(status, errorCount, onFixErrors, onStatusChange)
    layout.sections.forEach { section ->
        if (section == dealerBefore) DealerSection(dealer, dealerReady, onOpenSettings)
        ReviewSection(section, form, onEdit)
    }
    if (dealerBefore == null) DealerSection(dealer, dealerReady, onOpenSettings)
    // Outputs are only for forms that would pass at the RTO.
    val outputsEnabled = errorCount == 0 && dealerReady
    SectionCard(title = stringResource(R.string.section_outputs)) {
        if (!dealerReady) {
            Text(
                text = stringResource(R.string.review_dealer_needed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SecondaryButton(
            text = stringResource(R.string.action_share_pdf),
            onClick = onSharePdf,
            modifier = Modifier.fillMaxWidth(),
            enabled = outputsEnabled,
            loading = isSharing,
        )
        SecondaryButton(
            text = stringResource(R.string.action_vahan_copy),
            onClick = onVahanCopy,
            modifier = Modifier.fillMaxWidth(),
            enabled = outputsEnabled,
        )
    }
}

/** The application's stored status, which can be changed here, and whether the form is complete. */
@Composable
private fun ReviewStatus(
    status: ApplicationStatus,
    errorCount: Int,
    onFixErrors: () -> Unit,
    onStatusChange: (ApplicationStatus) -> Unit,
) {
    // Resolved here because AppDropdown's optionLabel isn't composable.
    val labels = ApplicationStatus.entries.associateWith { stringResource(it.label) }
    // Stacked, so the message keeps the full width at large font sizes.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(text = labels.getValue(status), tone = status.tone)
            Spacer(Modifier.weight(1f))
            if (errorCount > 0) {
                TextButton(onClick = onFixErrors) { Text(stringResource(R.string.action_fix)) }
            }
        }
        Text(
            text = when {
                errorCount > 0 -> pluralStringResource(R.plurals.review_errors, errorCount, errorCount)
                status.isSubmitted -> stringResource(R.string.review_submitted)
                else -> stringResource(R.string.review_ready)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        AppDropdown(
            label = stringResource(R.string.label_application_status),
            options = ApplicationStatus.entries,
            selected = status,
            onSelect = onStatusChange,
            optionLabel = labels::getValue,
        )
    }
}

/** Item 10, from Settings rather than the form. */
@Composable
private fun DealerSection(dealer: DealerProfile, isReady: Boolean, onOpenSettings: () -> Unit) {
    SectionCard(title = stringResource(R.string.section_dealer), onEdit = onOpenSettings) {
        if (isReady) {
            LabeledValue(label = stringResource(R.string.label_dealer_name), value = dealer.name.trim())
            LabeledValue(label = stringResource(R.string.label_dealer_address), value = dealer.address.formatted())
        } else {
            Text(
                text = stringResource(R.string.dealer_not_set_up),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The section's answers and the fields that apply, each showing exactly what will be saved. */
@Composable
private fun ReviewSection(section: FormSection, form: Form20, onEdit: (FormStep) -> Unit) {
    val fields = section.fields.map { it.field }
    SectionCard(title = section.label, onEdit = { onEdit(FormStep(section.key)) }) {
        section.fields.forEach { spec ->
            FormSwitch.before(spec.field, fields)?.let { switch ->
                LabeledValue(
                    label = stringResource(switch.label),
                    value = stringResource(if (form.isOn(switch)) R.string.yes else R.string.no),
                )
            }
            if (form.applies(spec.field)) LabeledValue(label = spec.caption(), value = form.displayValue(spec.field))
        }
    }
}
