package com.theloop.regassist.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.theloop.regassist.core.ui.theme.Spacing

private val ButtonHeight = 52.dp

/** Filled, full-width main action. Clicks are ignored while [loading]. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = { if (!loading) onClick() },
        modifier = modifier.fillMaxWidth().heightIn(min = ButtonHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
    ) {
        ButtonContent(text, loading)
    }
}

/** Outlined, full-width alternative action. Clicks are ignored while [loading]. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    OutlinedButton(
        onClick = { if (!loading) onClick() },
        modifier = modifier.fillMaxWidth().heightIn(min = ButtonHeight),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
    ) {
        ButtonContent(text, loading)
    }
}

// The label stays laid out (just hidden) so the button keeps its size while loading.
@Composable
private fun ButtonContent(text: String, loading: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        Text(text, modifier = Modifier.alpha(if (loading) 0f else 1f))
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ButtonsPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PrimaryButton(text = "Continue", onClick = {})
            PrimaryButton(text = "Continue", onClick = {}, loading = true)
            PrimaryButton(text = "Continue", onClick = {}, enabled = false)
            SecondaryButton(text = "Save draft", onClick = {})
            SecondaryButton(text = "Save draft", onClick = {}, loading = true)
        }
    }
}
