package com.theloop.regassist.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.theme.Spacing

/** Flat, outlined card that groups related content under a title, with an Edit button when [onEdit] is set. */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                if (onEdit != null) {
                    // Several cards share a screen, so say which one this button edits.
                    val description = stringResource(R.string.cd_edit_section, title)
                    TextButton(onClick = onEdit, modifier = Modifier.semantics { contentDescription = description }) {
                        Text(stringResource(R.string.action_edit))
                    }
                }
            }
            content()
        }
    }
}

@ThemePreviews
@Composable
private fun SectionCardPreview() {
    PreviewSurface {
        SectionCard(
            title = "Vehicle details",
            onEdit = {},
        ) {
            AppTextField(value = "", onValueChange = {}, label = "Chassis number")
            AppTextField(value = "", onValueChange = {}, label = "Engine number")
        }
    }
}
