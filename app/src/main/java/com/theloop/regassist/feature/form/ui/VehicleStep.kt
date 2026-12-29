package com.theloop.regassist.feature.form.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.UppercaseTransformation
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.VehicleDetails

// Codes are typed in caps with no autocorrect. Keyboards may ignore the caps hint, so they are also shown uppercased.
private val CodeKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Characters,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
    imeAction = ImeAction.Next,
)

@Composable
internal fun VehicleStep(vehicle: VehicleDetails, context: FormFieldContext, onNext: () -> Unit) {
    FormTextField(
        field = Form20Field.ChassisNumber,
        value = vehicle.chassisNumber,
        label = R.string.label_chassis,
        helperText = R.string.helper_chassis,
        context = context,
        keyboardOptions = CodeKeyboard,
        visualTransformation = UppercaseTransformation,
    )
    FormTextField(
        field = Form20Field.EngineNumber,
        value = vehicle.engineNumber,
        label = R.string.label_engine,
        context = context,
        keyboardOptions = CodeKeyboard,
        visualTransformation = UppercaseTransformation,
        keyboardActions = KeyboardActions(onNext = { onNext() }),
    )
}
