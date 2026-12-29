package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
) {
    val supportingText = error ?: helperText
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        shape = MaterialTheme.shapes.small,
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
