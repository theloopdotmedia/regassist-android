package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.theloop.regassist.core.ui.theme.Spacing

/** The app's outlined card on the surface color. */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
        content = content,
    )
}

@ThemePreviews
@Composable
private fun AppCardPreview() {
    PreviewSurface {
        AppCard { Text("Card content", Modifier.padding(Spacing.md)) }
    }
}
