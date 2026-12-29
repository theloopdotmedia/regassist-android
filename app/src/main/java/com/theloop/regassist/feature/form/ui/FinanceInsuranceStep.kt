package com.theloop.regassist.feature.form.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppSwitch
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.feature.form.domain.FinanceDetails
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.InsuranceDetails
import java.time.LocalDate

@Composable
internal fun FinanceInsuranceStep(
    finance: FinanceDetails,
    insurance: InsuranceDetails,
    context: FormFieldContext,
    onHypothecatedChange: (Boolean) -> Unit,
    onValidityChange: (LocalDate) -> Unit,
) {
    SectionCard(title = stringResource(R.string.section_finance)) {
        AppSwitch(
            checked = finance.isHypothecated,
            onCheckedChange = onHypothecatedChange,
            label = stringResource(R.string.label_hypothecated),
            description = stringResource(R.string.description_hypothecated),
        )
        AnimatedVisibility(visible = finance.isHypothecated) {
            FormTextField(
                field = Form20Field.FinancierName,
                value = finance.financierName,
                label = R.string.label_financier,
                context = context,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )
        }
    }
    SectionCard(title = stringResource(R.string.section_insurance)) {
        // Done closes the keyboard; validity is picked from a calendar next.
        FormTextField(
            field = Form20Field.InsurancePolicyNumber,
            value = insurance.policyNumber,
            label = R.string.label_policy_number,
            context = context,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
        )
        FormDateField(
            field = Form20Field.InsuranceValidity,
            value = insurance.validUntil,
            label = R.string.label_valid_until,
            context = context,
            onValueChange = onValidityChange,
        )
    }
}
