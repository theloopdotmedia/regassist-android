package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.theme.Spacing

/** The top bar of a full-screen flow: a close button, then a title or other [content]. */
@Composable
fun CloseTopBar(
    closeDescription: String,
    onClose: () -> Unit,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .statusBarsPadding()
            .padding(start = Spacing.xs, end = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = verticalAlignment,
    ) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = closeDescription)
        }
        content()
    }
}

@ThemePreviews
@Composable
private fun CloseTopBarPreview() {
    PreviewSurface {
        CloseTopBar(closeDescription = "Close", onClose = {}) {
            Text("Title", style = MaterialTheme.typography.titleLarge)
        }
    }
}
