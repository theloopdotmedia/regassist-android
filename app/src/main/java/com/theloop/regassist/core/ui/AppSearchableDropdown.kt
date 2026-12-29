package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.theloop.regassist.R

/**
 * Dropdown that filters its options as the user types. Only an option from the list can be
 * selected; leaving the field restores the selected option's label.
 * Focusing the field selects its label, so typing starts a new search.
 * Pressing IME Next when one option matches selects it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AppSearchableDropdown(
    label: String,
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    optionLabel: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
) {
    val selectedLabel = selected?.let(optionLabel).orEmpty()
    var query by remember(selectedLabel) { mutableStateOf(TextFieldValue(selectedLabel)) }
    var expanded by remember { mutableStateOf(false) }
    // Showing the selected label means nothing has been typed yet, so list everything.
    val matches = if (query.text == selectedLabel) {
        options
    } else {
        options.filter { optionLabel(it).contains(query.text.trim(), ignoreCase = true) }
    }

    fun select(option: T) {
        query = TextFieldValue(optionLabel(option))
        expanded = false
        onSelect(option)
    }

    // Closing without choosing abandons the search, so show the selection again.
    fun dismiss() {
        query = TextFieldValue(selectedLabel)
        expanded = false
    }

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (it) expanded = true else dismiss() },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                expanded = true
            },
            label = { Text(label) },
            enabled = enabled,
            singleLine = true,
            isError = error != null,
            shape = MaterialTheme.shapes.small,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = {
                    val only = matches.singleOrNull()
                    if (only != null) select(only) else defaultKeyboardAction(ImeAction.Next)
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled)
                .onFocusChanged {
                    if (it.isFocused) {
                        // Selected, so typing replaces the label instead of mixing with it.
                        query = query.copy(selection = TextRange(0, query.text.length))
                    } else {
                        dismiss()
                    }
                },
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = ::dismiss) {
            if (matches.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.no_matches)) },
                    onClick = {},
                    enabled = false,
                )
            }
            matches.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { select(option) })
            }
        }
    }
}

@ThemePreviews
@Composable
private fun AppSearchableDropdownPreview() {
    PreviewSurface {
        Column {
            AppSearchableDropdown(
                label = "Maker",
                options = listOf("Honda", "TVS"),
                selected = "Honda",
                onSelect = {},
                optionLabel = { it },
            )
            AppSearchableDropdown(
                label = "Model",
                options = emptyList<String>(),
                selected = null,
                onSelect = {},
                optionLabel = { it },
                enabled = false,
            )
        }
    }
}
