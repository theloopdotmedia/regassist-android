package com.theloop.regassist.feature.form.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppSwitch
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.AddressKind
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.applies

/** The finance note, then items 37 to 39: insurance, or its exemption, and the fee. */
@Composable
internal fun FinanceInsuranceStep(
    form: Form20,
    context: FormFieldContext,
    onFinanceTypeChange: (FinanceType) -> Unit,
    onInsuranceExemptedChange: (Boolean) -> Unit,
) {
    val finance = form.finance
    val insurance = form.insurance
    SectionCard(title = stringResource(R.string.section_finance)) {
        FormDropdown(
            field = Form20Field.FinanceType,
            options = FinanceType.entries,
            selected = finance.type,
            optionLabel = { it.label },
            onSelect = onFinanceTypeChange,
            context = context,
        )
        AnimatedVisibility(visible = form.applies(Form20Field.FinancierName)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FormTextField(Form20Field.FinancierName, finance.financierName, context, TextKeyboard)
                AddressFields(AddressKind.Financier, finance.financierAddress, context)
            }
        }
    }
    SectionCard(title = stringResource(R.string.section_insurance)) {
        AppSwitch(
            checked = insurance.exempted,
            onCheckedChange = onInsuranceExemptedChange,
            label = stringResource(R.string.label_insurance_exempted),
            description = stringResource(R.string.description_insurance_exempted),
        )
        if (insurance.exempted) {
            FormTextField(
                Form20Field.ExemptionOrderReference,
                insurance.exemptionOrderReference,
                context,
                CodeKeyboard,
            )
        } else {
            FormTextField(Form20Field.InsuranceNumber, insurance.certificateOrCoverNoteNumber, context, CodeKeyboard)
            FormDateField(Form20Field.InsuranceDate, insurance.date, context)
            FormTextField(Form20Field.InsuranceCompany, insurance.companyName, context, TextKeyboard)
            FormDateField(Form20Field.InsuranceValidFrom, insurance.validFrom, context)
            FormDateField(Form20Field.InsuranceValidTo, insurance.validTo, context)
        }
    }
    SectionCard(title = stringResource(R.string.section_fee)) {
        FormTextField(
            field = Form20Field.FeePaid,
            value = form.fee.feePaid,
            context = context,
            keyboardOptions = DecimalKeyboard,
            helperText = R.string.helper_fee,
        )
        FormDateField(Form20Field.FeeDate, form.fee.feeDate, context)
    }
}
