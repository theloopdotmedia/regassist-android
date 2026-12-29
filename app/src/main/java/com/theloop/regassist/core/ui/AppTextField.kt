package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.theme.Spacing

/**
 * Single-line text field. [error] replaces [helperText] when set.
 * A scan icon is shown when [onScanClick] is provided.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    error: String? = null,
    onScanClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val supportingText = error ?: helperText
    // Tracks the cursor so a pre-filled field focused from code or IME Next starts at the end,
    // not at position 0. Text set from outside (a loaded draft, filtering) also moves it to the end.
    var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (fieldValue.text == value) fieldValue else TextFieldValue(value, TextRange(value.length))
    OutlinedTextField(
        value = shown,
        onValueChange = {
            fieldValue = it
            if (it.text != value) onValueChange(it.text)
        },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        supportingText = supportingText?.let { { Text(it) } },
        trailingIcon = onScanClick?.let {
            {
                IconButton(onClick = it) {
                    Icon(
                        painter = painterResource(R.drawable.ic_scan),
                        contentDescription = stringResource(R.string.cd_scan),
                    )
                }
            }
        },
    )
}

/**
 * Shows text in capitals without changing the value. Rewriting the value while typing
 * desyncs the keyboard and drops characters, so callers uppercase on save instead.
 */
val UppercaseTransformation = VisualTransformation { text ->
    // Per-char uppercasing keeps the length, so offsets map one to one.
    val upper = String(CharArray(text.length) { text[it].uppercaseChar() })
    TransformedText(AnnotatedString(upper), OffsetMapping.Identity)
}

@ThemePreviews
@Composable
private fun AppTextFieldPreview() {
    PreviewSurface {
        Column {
            AppTextField(
                value = "MH12AB1234",
                onValueChange = {},
                label = "Chassis number",
                helperText = "17 characters, printed on the frame",
                onScanClick = {},
            )
            AppTextField(
                value = "MH12",
                onValueChange = {},
                label = "Engine number",
                error = "Engine number is too short",
            )
            AppTextField(value = "", onValueChange = {}, label = "Owner name")
        }
    }
}
