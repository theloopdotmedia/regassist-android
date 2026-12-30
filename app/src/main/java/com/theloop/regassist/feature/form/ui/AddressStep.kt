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
import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.AddressKind
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.applies

/** Items 3 to 5: permanent and temporary addresses and how long the owner has lived there. */
@Composable
internal fun AddressStep(form: Form20, context: FormFieldContext, onSameAddressChange: (Boolean) -> Unit) {
    val owner = form.owner
    SectionCard(title = stringResource(R.string.section_permanent_address)) {
        AddressFields(AddressKind.Permanent, owner.permanentAddress, context)
    }
    SectionCard(title = stringResource(R.string.section_temporary_address)) {
        AppSwitch(
            checked = owner.temporarySameAsPermanent,
            onCheckedChange = onSameAddressChange,
            label = stringResource(R.string.label_same_as_permanent),
            description = stringResource(R.string.description_same_as_permanent),
        )
        AnimatedVisibility(visible = form.applies(Form20Field.TemporaryLine1)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AddressFields(AddressKind.Temporary, owner.temporaryAddress, context)
            }
        }
        FormTextField(Form20Field.DurationOfStay, owner.durationOfStay, context, TextKeyboard)
    }
}

/** One text field per part of an address, used for the owner's and the financier's. */
@Composable
internal fun AddressFields(kind: AddressKind, address: Address, context: FormFieldContext) {
    AddressPart.entries.forEach { part ->
        FormTextField(
            field = kind.fields.getValue(part),
            value = address[part],
            context = context,
            keyboardOptions = if (part == AddressPart.PinCode) NumberKeyboard else TextKeyboard,
            helperText = R.string.helper_optional.takeIf { part == AddressPart.Line2 },
        )
    }
}
