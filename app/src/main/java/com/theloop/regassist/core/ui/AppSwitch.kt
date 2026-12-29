package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.theloop.regassist.core.ui.theme.Spacing

/** Switch with a label and description. The whole row is the touch target. */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The row handles toggling, so the switch itself isn't separately clickable.
        Switch(checked = checked, onCheckedChange = null)
    }
}

@ThemePreviews
@Composable
private fun AppSwitchPreview() {
    PreviewSurface {
        Column {
            AppSwitch(
                checked = true,
                onCheckedChange = {},
                label = "Vehicle is hypothecated",
                description = "Bought on a loan from a bank or NBFC",
            )
            AppSwitch(
                checked = false,
                onCheckedChange = {},
                label = "Vehicle is hypothecated",
                description = "Bought on a loan from a bank or NBFC",
            )
        }
    }
}
