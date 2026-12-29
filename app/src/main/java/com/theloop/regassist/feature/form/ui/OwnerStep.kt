package com.theloop.regassist.feature.form.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.theloop.regassist.R
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.OwnerDetails

@Composable
internal fun OwnerStep(owner: OwnerDetails, context: FormFieldContext, onNext: () -> Unit) {
    FormTextField(
        field = Form20Field.OwnerName,
        value = owner.name,
        label = R.string.label_owner_name,
        context = context,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Next,
        ),
    )
    FormTextField(
        field = Form20Field.Mobile,
        value = owner.mobile,
        label = R.string.label_mobile,
        context = context,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
    )
    FormTextField(
        field = Form20Field.PinCode,
        value = owner.pinCode,
        label = R.string.label_pin_code,
        context = context,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
    )
}
